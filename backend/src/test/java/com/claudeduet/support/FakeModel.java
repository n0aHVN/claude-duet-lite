package com.claudeduet.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Local stand-in for OpenRouter. Gives the prepared answers in order and keeps the requests. */
public final class FakeModel {

	public static final String KEY = "test-model-key";

	private final HttpServer server;

	private record Prepared(String finishReason, String content, List<Map<String, Object>> toolCalls) {
	}

	private final Queue<Prepared> answers = new ConcurrentLinkedQueue<>();

	/** Answers for the worker with these tools, because two workers ask at the same time. */
	private final Map<String, Queue<Prepared>> byTools = new ConcurrentHashMap<>();

	private final AtomicInteger calls = new AtomicInteger();

	private final Queue<Integer> failures = new ConcurrentLinkedQueue<>();

	public final List<JsonNode> requests = new CopyOnWriteArrayList<>();

	/** Answer to every choice of a Skill for an agent. These calls are not in {@link #requests}. Null: like any other call. */
	public volatile String skill;

	/** Answer to every plan of an agent. These calls are not in {@link #requests}. Null: like any other call. */
	public volatile String plan;

	/** Answer to every search for meetings of a brief or an email. These calls are not in {@link #requests}. Null: like any other call. */
	public volatile String meetings;

	/**
	 * Gives the entry of one email in every ranking, from the email as the prompt shows it. Unlike the three above, these
	 * calls are in {@link #requests}. Null: like any other call.
	 */
	public volatile Function<JsonNode, String> ranking;

	/** The same for the texts of an hourly message. */
	public volatile Function<JsonNode, String> writing;

	public volatile int status;

	public FakeModel() {
		try {
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		reset();
		server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		server.createContext("/chat/completions", exchange -> {
			JsonNode request = JsonMapper.shared().readTree(exchange.getRequestBody().readAllBytes());
			boolean choosesSkill = skill != null && request.at("/response_format/json_schema/name").asString("").equals("skill_selection");
			boolean plans = plan != null && request.at("/response_format/json_schema/name").asString("").equals("agent_plan");
			boolean readsMeetings = meetings != null && request.at("/response_format/json_schema/name").asString("").equals("meeting_reading");
			boolean automatic = choosesSkill || plans || readsMeetings;
			if (!automatic) {
				requests.add(request);
			}
			Integer failure = automatic ? null : failures.poll();
			Prepared answer = automatic
					? new Prepared("stop", plans ? plan : readsMeetings ? meetings : "{\"skill\":\"" + skill + "\"}", List.of())
					: (failure != null) ? null
							: (forEach(request) != null) ? answerAll(request.at("/messages/1/content").asString(), forEach(request))
									: next(request);
			// Without a prepared answer the call fails, so a test cannot pass by accident.
			int code = (failure != null) ? failure : (status == 200 && answer == null) ? 500 : status;
			byte[] body = JsonMapper.shared()
				.writeValueAsBytes(Map.of("model", "test/model-2026", "choices",
						List.of(Map.of("finish_reason", (answer != null) ? answer.finishReason() : "stop", "message",
								Map.of("content", (answer != null) ? answer.content() : "", "tool_calls",
										(answer != null) ? answer.toolCalls() : List.of()))),
						"usage", Map.of("prompt_tokens", 100, "completion_tokens", 20, "cost", 0.0004)));
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(code, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	private Function<JsonNode, String> forEach(JsonNode request) {
		return switch (request.at("/response_format/json_schema/name").asString("")) {
			case "email_ranking" -> ranking;
			case "hourly_update" -> writing;
			default -> null;
		};
	}

	private static Prepared answerAll(String prompt, Function<JsonNode, String> answer) {
		String emails = prompt.substring(prompt.lastIndexOf("<emails>") + 8, prompt.lastIndexOf("</emails>"))
			.replace("&lt;", "<")
			.replace("&gt;", ">")
			.replace("&amp;", "&");
		return new Prepared("stop", JsonMapper.shared()
			.readTree(emails)
			.valueStream()
			.map(answer)
			.collect(Collectors.joining(",", "{\"emails\":[", "]}")), List.of());
	}

	private Prepared next(JsonNode request) {
		String prompt = request.at("/messages/1/content").asString("");
		return byTools.entrySet()
			.stream()
			.filter(entry -> prompt.contains(tools(entry.getKey())))
			.findFirst()
			.map(Map.Entry::getValue)
			.orElse(answers)
			.poll();
	}

	private static String tools(String first) {
		return "Tools: " + first;
	}

	/** Moves everything that is prepared so far to the worker whose first tool this is. */
	public void forWorker(String firstTool) {
		Queue<Prepared> own = byTools.computeIfAbsent(firstTool, any -> new ConcurrentLinkedQueue<>());
		own.addAll(answers);
		answers.clear();
	}

	/** The user messages that the worker with this first tool sent. */
	public List<String> promptsOf(String firstTool) {
		return requests.stream()
			.map(request -> request.at("/messages/1/content").asString(""))
			.filter(prompt -> prompt.contains(tools(firstTool)))
			.toList();
	}

	public void reset() {
		answers.clear();
		byTools.clear();
		failures.clear();
		requests.clear();
		status = 200;
		skill = "none";
		ranking = null;
		writing = null;
		meetings = "{\"meetings\":[]}";
		plan = "{\"steps\":[{\"action\":\"SEARCH_EMAIL\",\"done_when\":\"READ_SUCCEEDED\"}]}";
	}

	public void answer(String... contents) {
		List.of(contents).forEach(content -> answers.add(new Prepared("stop", content, List.of())));
	}

	/** One answer that asks for tools, each written as {@code name {"argument": "value"}}. */
	public void askFor(String... tools) {
		answers.add(new Prepared("tool_calls", "", Stream.of(tools).map(tool -> tool.split(" ", 2)).map(tool -> Map.<String, Object>of(
				"id", "call_" + calls.incrementAndGet(), "type", "function", "function", Map.of("name", tool[0], "arguments", tool[1])))
			.toList()));
	}

	/** The next calls fail with these statuses, before any prepared answer is given. */
	public void failFirst(Integer... statuses) {
		failures.addAll(List.of(statuses));
	}

	/** The user message of one request. */
	public String prompt(int request) {
		return requests.get(request).at("/messages/1/content").asString();
	}

	/** The last message of one request, such as the result of a tool. */
	public String lastMessage(int request) {
		JsonNode messages = requests.get(request).path("messages");
		return messages.get(messages.size() - 1).path("content").asString();
	}

	public Map<String, String> properties() {
		return Map.of("app.llm.base-url", "http://127.0.0.1:" + server.getAddress().getPort(), "app.llm.api-key", KEY,
				"app.llm.model", "test/model", "app.llm.routing-model", "test/routing", "app.llm.email-model", "",
				"app.llm.agent-model", "test/agent");
	}

}
