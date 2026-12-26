package com.claudeduet.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Local stand-in for OpenRouter. Gives the prepared answers in order and keeps the requests. */
public final class FakeModel {

	public static final String KEY = "test-model-key";

	private final HttpServer server;

	private final Queue<String> answers = new ConcurrentLinkedQueue<>();

	private final Queue<Integer> failures = new ConcurrentLinkedQueue<>();

	public final List<JsonNode> requests = new CopyOnWriteArrayList<>();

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
			requests.add(JsonMapper.shared().readTree(exchange.getRequestBody().readAllBytes()));
			Integer failure = failures.poll();
			String answer = (failure == null) ? answers.poll() : null;
			// Without a prepared answer the call fails, so a test cannot pass by accident.
			int code = (failure != null) ? failure : (status == 200 && answer == null) ? 500 : status;
			byte[] body = JsonMapper.shared()
				.writeValueAsBytes(Map.of("model", "test/model-2026", "choices",
						List.of(Map.of("finish_reason", "stop", "message",
								Map.of("content", (answer != null) ? answer : ""))),
						"usage", Map.of("prompt_tokens", 100, "completion_tokens", 20, "cost", 0.0004)));
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(code, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	public void reset() {
		answers.clear();
		failures.clear();
		requests.clear();
		status = 200;
	}

	public void answer(String... contents) {
		answers.addAll(List.of(contents));
	}

	/** The next calls fail with these statuses, before any prepared answer is given. */
	public void failFirst(Integer... statuses) {
		failures.addAll(List.of(statuses));
	}

	/** The user message of one request. */
	public String prompt(int request) {
		return requests.get(request).at("/messages/1/content").asString();
	}

	public Map<String, String> properties() {
		return Map.of("app.llm.base-url", "http://127.0.0.1:" + server.getAddress().getPort(), "app.llm.api-key", KEY,
				"app.llm.model", "test/model", "app.llm.routing-model", "test/routing", "app.llm.email-model", "");
	}

}
