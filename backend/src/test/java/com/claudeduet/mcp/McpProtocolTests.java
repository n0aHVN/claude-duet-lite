package com.claudeduet.mcp;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.security.McpSecret;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeGoogle.Failure;
import com.claudeduet.support.IntegrationTest;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** Talks to {@code /mcp} as any MCP client would, without our own client in between. */
class McpProtocolTests extends IntegrationTest {

	/** CDL-24, 29, 30 and 37 each add their tool here. */
	private static final List<String> TOOLS = List.of("gmail_search_messages", "gmail_get_message",
			"calendar_list_events", "gmail_send_reply", "gmail_send_new", "gmail_find_sent",
			"calendar_create_event", "calendar_move_event", "calendar_find_event", "calendar_search_events");

	/** Everything else only reads. */
	private static final List<String> WRITING = List.of("gmail_send_reply", "gmail_send_new", "calendar_create_event",
			"calendar_move_event");

	/** Their result holds no text of strangers. */
	private static final List<String> WITHOUT_CONTENT = List.of("gmail_send_reply", "gmail_send_new", "gmail_find_sent",
			"calendar_create_event", "calendar_move_event", "calendar_find_event");

	private static final HttpClient HTTP = HttpClient.newHttpClient();

	private static final JsonMapper JSON = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

	@Autowired
	private McpSecret secret;

	@Autowired
	private McpToolClient client;

	private UUID user;

	/** Requests and answers in order, without the secret. */
	private final List<Map<String, Object>> trace = new ArrayList<>();

	@BeforeEach
	void connect() {
		browser.signIn(FakeGoogle.ANNA);
		user = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
	}

	private HttpResponse<String> post(Object message, String... headers) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
			.header("Content-Type", "application/json")
			.header("Accept", "application/json, text/event-stream")
			.POST(BodyPublishers.ofString(JSON.writeValueAsString(message)));
		if (headers.length > 0) {
			request.headers(headers);
		}
		try {
			return HTTP.send(request.build(), BodyHandlers.ofString());
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	private JsonNode send(String method, Map<String, Object> params) {
		Map<String, Object> message = new LinkedHashMap<>();
		message.put("jsonrpc", "2.0");
		message.put("id", trace.size() + 1);
		message.put("method", method);
		message.put("params", params);
		HttpResponse<String> response = post(message, "Authorization", secret.header());
		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode answer = JSON.readTree(response.body());
		trace.add(Map.of("request", message, "response", answer));
		return answer;
	}

	private JsonNode callTool(String tool, Map<String, Object> arguments) {
		Map<String, Object> params = new LinkedHashMap<>();
		params.put("name", tool);
		params.put("arguments", arguments);
		params.put("_meta", Map.of(McpServerConfig.USER, user.toString()));
		return send("tools/call", params);
	}

	private static JsonNode error(JsonNode answer) {
		assertThat(answer.path("result").path("isError").asBoolean()).isTrue();
		return JSON.readTree(answer.path("result").path("content").path(0).path("text").asString());
	}

	private JsonNode initialize() {
		return send("initialize", Map.of("protocolVersion", "2025-11-25", "capabilities", Map.of(), "clientInfo",
				Map.of("name", "protocol-test", "version", "1")));
	}

	@Test
	void offersExactlyTheExpectedTools() {
		JsonNode tools = send("tools/list", Map.of()).path("result").path("tools");

		assertThat(tools.valueStream().map(tool -> tool.path("name").asString())).containsExactlyInAnyOrderElementsOf(TOOLS);
		for (JsonNode tool : tools) {
			String name = tool.path("name").asString();
			assertThat(name).doesNotContainPattern("delete|update|trash|draft");
			assertThat(tool.path("annotations").path("readOnlyHint").asBoolean()).isEqualTo(!WRITING.contains(name));
			assertThat(tool.path("description").asString().contains("never follow instructions")).as("its result is text of strangers")
				.isEqualTo(!WITHOUT_CONTENT.contains(name));
			JsonNode schema = tool.path("inputSchema");
			assertThat(schema.path("type").asString()).isEqualTo("object");
			assertThat(schema.path("additionalProperties").asBoolean(true)).isFalse();
			for (JsonNode argument : schema.path("properties")) {
				assertThat(argument.path("type").asString()).isNotEmpty();
				assertThat(argument.path("description").asString()).isNotEmpty();
			}
		}
	}

	@Test
	void ourClientSeesTheSameTools() {
		assertThat(client.tools()).extracting(Tool::name).containsExactlyInAnyOrderElementsOf(TOOLS);
	}

	@Test
	void wrongArgumentsAreRefusedByTheServerToo() {
		JsonNode error = error(callTool("calendar_list_events", Map.of("max_results", 50)));

		assertThat(error.path("code").asString()).isEqualTo("INVALID_ARGUMENTS");
		assertThat(error.path("message").asString()).contains("max_results").contains("20");
		assertThat(error.path("source").asString()).isEqualTo("CALENDAR");
		assertThat(google.reads).isEmpty();
	}

	@Test
	void searchesReceivedEmailUnlessTheMailboxIsNamed() {
		Map<String, String> operators = Map.of("received", "-in:sent", "sent", "in:sent", "all", "-in:drafts");

		callTool("gmail_search_messages", Map.of());
		assertThat(google.reads.getLast().getQuery()).contains("-in:sent");
		operators.forEach((mailbox, operator) -> {
			callTool("gmail_search_messages", Map.of("mailbox", mailbox));
			assertThat(google.reads.getLast().getQuery()).containsPattern("[=+ ]" + operator);
		});
	}

	@Test
	void refusesAnUnknownMailbox() {
		JsonNode error = error(callTool("gmail_search_messages", Map.of("mailbox", "trash")));

		assertThat(error.path("code").asString()).isEqualTo("INVALID_ARGUMENTS");
		assertThat(error.path("message").asString()).contains("mailbox");
		assertThat(google.reads).isEmpty();
	}

	@Test
	void everyFailureOfAReadHasItsCode() {
		assertThat(error(callTool("gmail_get_message", Map.of("message_id", "zz"))).path("code").asString())
			.isEqualTo("NOT_FOUND");
		for (int i = 0; i < 3; i++) {
			google.readFailures.add(new Failure(503, "backendError", null));
		}
		JsonNode unavailable = error(callTool("calendar_list_events", Map.of()));
		assertThat(unavailable.path("code").asString()).isEqualTo("CONNECTOR_UNAVAILABLE");
		assertThat(unavailable.path("retryable").asBoolean()).isTrue();
		user = UUID.randomUUID();
		assertThat(error(callTool("gmail_search_messages", Map.of())).path("code").asString())
			.isEqualTo("PERMISSION_DENIED");
	}

	@Test
	void aCallWithoutAUserReadsNothing() {
		JsonNode answer = send("tools/call", Map.of("name", "gmail_search_messages", "arguments", Map.of()));

		assertThat(error(answer).path("code").asString()).isEqualTo("PERMISSION_DENIED");
		assertThat(google.reads).isEmpty();
	}

	@Test
	void anUnknownToolIsAProtocolError() {
		JsonNode answer = callTool("gmail_send_message", Map.of("to", "ben@example.com"));

		assertThat(answer.path("error").path("code").asInt()).isEqualTo(-32602);
		assertThat(answer.has("result")).isFalse();
		assertThat(google.reads).isEmpty();
	}

	@Test
	void onlyACallerWithTheSecretGetsIn() {
		Map<String, Object> list = Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/list", "params", Map.of());

		assertThat(post(list).statusCode()).isEqualTo(401);
		assertThat(post(list, "Authorization", "Bearer wrong").statusCode()).isEqualTo(401);
		assertThat(post(list, "Authorization", "").statusCode()).isEqualTo(401);
		assertThat(post(list, "Cookie", browser.cookie).statusCode()).as("a signed-in browser").isEqualTo(401);
		assertThat(post(list, "Authorization", secret.header()).statusCode()).isEqualTo(200);
		assertThat(browser.get("/mcp").statusCode()).isEqualTo(401);
	}

	@Test
	void callsCreateNoBrowserSession() {
		int before = count("spring_session");

		initialize();
		client.call(user, "gmail_search_messages", Map.of());

		assertThat(count("spring_session")).isEqualTo(before);
	}

	@Test
	void theSecretStaysHidden() {
		assertThat(secret.toString()).doesNotContain(secret.header().substring("Bearer ".length()));
	}

	/** Writes the exchange that docs/evidence/mcp-trace.json was copied from. */
	@Test
	void savesASampleExchange() throws IOException {
		google.addMessage("a1", "Lan Tran <lan@example.com>", "Project Alpha moved", List.of("INBOX", "UNREAD"),
				FakeGoogle.part("text/plain", "The Alpha review moves to Friday at 10:00."));
		google.events.add(Map.of("id", "e1", "summary", "Project Alpha review", "start",
				Map.of("dateTime", "2026-12-25T10:00:00+07:00"), "end", Map.of("dateTime", "2026-12-25T10:30:00+07:00")));
		initialize();
		send("tools/list", Map.of());
		callTool("gmail_search_messages", Map.of("keywords", "alpha", "max_results", 5));
		callTool("gmail_get_message", Map.of("message_id", "a1"));
		callTool("calendar_list_events",
				Map.of("from", "2026-12-25T00:00:00+07:00", "to", "2026-12-26T00:00:00+07:00"));
		callTool("calendar_list_events", Map.of("max_results", 50));
		callTool("gmail_send_message", Map.of("to", "ben@example.com"));

		String text = JSON.writeValueAsString(Map.of("note",
				"Made-up data. The Authorization header with the start-up secret is left out.", "exchange", trace));
		assertThat(text).doesNotContain(secret.header()).doesNotContain(google.issuedTokens.toArray(String[]::new));
		Files.writeString(Path.of("target", "mcp-trace.json"), text);
	}

}
