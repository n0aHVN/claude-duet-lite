package com.claudeduet.llm;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.ModelClient.ToolChoice;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.StopReason;
import com.claudeduet.llm.ModelException.Reason;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class OpenRouterClientTests {

	private static final String KEY = "test-key";

	private static final JsonNode SCHEMA = JsonMapper.shared().readTree("{\"type\":\"object\"}");

	private HttpServer server;

	private int status = 200;

	private String retryAfter;

	private String response;

	private int calls;

	private String authorization;

	private JsonNode request;

	/** How many bytes of the answer arrive before the server stalls; negative means it never stalls. */
	private int stallAfter = -1;

	private final CountDownLatch finished = new CountDownLatch(1);

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/chat/completions", exchange -> {
			calls++;
			authorization = exchange.getRequestHeaders().getFirst("Authorization");
			request = JsonMapper.shared().readTree(exchange.getRequestBody().readAllBytes());
			byte[] body = response.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			if (retryAfter != null) {
				exchange.getResponseHeaders().add("Retry-After", retryAfter);
			}
			if (stallAfter == 0) {
				stall();
			}
			exchange.sendResponseHeaders(status, body.length);
			if (stallAfter > 0) {
				exchange.getResponseBody().write(body, 0, stallAfter);
				exchange.getResponseBody().flush();
				stall();
			}
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void stop() {
		finished.countDown();
		server.stop(0);
	}

	/** Much longer than the time limit of the client, but the test ends it earlier. */
	private void stall() {
		try {
			finished.await(5, TimeUnit.SECONDS);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private OpenRouterClient client(String key) {
		return new OpenRouterClient("http://localhost:" + server.getAddress().getPort(), key, "test/model", "test/routing", " ", "test/agent",
				500, Duration.ofMillis(300), 5, Duration.ofMillis(200));
	}

	private Reply call() {
		return client(KEY).complete(List.of(new Message("user", "secret email text")), "answer", SCHEMA);
	}

	private ModelException failure() {
		return catchThrowableOfType(ModelException.class, this::call);
	}

	private static String answer(String finishReason, String message) {
		return """
				{"model":"test/model-2026","choices":[{"finish_reason":"%s","message":%s}],
				"usage":{"prompt_tokens":12,"completion_tokens":7,"cost":0.0004}}""".formatted(finishReason, message);
	}

	@Test
	void asksForStrictOutputAndReadsTheReply() {
		response = answer("stop", "{\"content\":\"{}\",\"refusal\":null}");

		Reply reply = call();

		assertThat(reply.content()).isEqualTo("{}");
		assertThat(reply.modelId()).isEqualTo("test/model-2026");
		assertThat(reply.inputTokens()).isEqualTo(12);
		assertThat(reply.outputTokens()).isEqualTo(7);
		assertThat(reply.costUsd()).isEqualByComparingTo("0.0004");
		assertThat(authorization).isEqualTo("Bearer " + KEY);
		assertThat(request.at("/model").asString()).isEqualTo("test/model");
		assertThat(request.at("/max_tokens").asInt()).isEqualTo(500);
		assertThat(request.at("/messages/0/role").asString()).isEqualTo("user");
		assertThat(request.at("/response_format/json_schema/strict").asBoolean()).isTrue();
		assertThat(request.at("/response_format/json_schema/schema")).isEqualTo(SCHEMA);
		assertThat(request.at("/provider/require_parameters").asBoolean()).isTrue();
	}

	private static final Tool SEARCH = new Tool("search", "Searches", SCHEMA);

	private Reply step(ToolChoice choice, Message... messages) {
		return client(KEY).complete(new Request(List.of(messages), "agent_step", null, List.of(SEARCH), choice, 1500));
	}

	private static String toolCalls(String finishReason) {
		return answer(finishReason, """
				{"content":null,"tool_calls":[{"id":"a","type":"function","function":{"name":"search","arguments":"{\\"q\\":1}"}},
				{"id":"b","type":"function","function":{"name":"search","arguments":""}}]}""");
	}

	@Test
	void offersToolsAndReadsWhatTheModelAsksFor() {
		response = toolCalls("tool_calls");

		Reply reply = step(ToolChoice.AUTO, new Message("user", "Who wrote?"));

		assertThat(reply.stopReason()).isEqualTo(StopReason.TOOL_CALLS);
		assertThat(reply.content()).isEmpty();
		assertThat(reply.toolCalls()).containsExactly(new ToolCall("a", "search", "{\"q\":1}"), new ToolCall("b", "search", ""));
		assertThat(request.at("/model").asString()).isEqualTo("test/agent");
		assertThat(request.at("/max_tokens").asInt()).isEqualTo(1500);
		assertThat(request.at("/tools/0/type").asString()).isEqualTo("function");
		assertThat(request.at("/tools/0/function/name").asString()).isEqualTo("search");
		assertThat(request.at("/tools/0/function/strict").asBoolean()).isTrue();
		assertThat(request.at("/tools/0/function/parameters")).isEqualTo(SCHEMA);
		assertThat(request.at("/tool_choice").asString()).isEqualTo("auto");
		assertThat(request.at("/parallel_tool_calls").asBoolean()).isTrue();
		assertThat(request.has("response_format")).isFalse();
		assertThat(request.at("/provider/zdr").asBoolean()).isTrue();
	}

	@Test
	void sendsResultsBackWithTheIdOfTheirCall() {
		response = answer("stop", "{\"content\":\"DONE\"}");
		Reply asked = new Reply("", "test/agent", 1, 1, null, StopReason.TOOL_CALLS, List.of(new ToolCall("a", "search", "{}")));

		step(ToolChoice.NONE, new Message("user", "Who wrote?"), Message.asking(asked), Message.result("a", "Lan"));

		assertThat(request.at("/tool_choice").asString()).isEqualTo("none");
		assertThat(request.at("/messages/1/role").asString()).isEqualTo("assistant");
		assertThat(request.at("/messages/1/tool_calls/0/id").asString()).isEqualTo("a");
		assertThat(request.at("/messages/1/tool_calls/0/function/name").asString()).isEqualTo("search");
		assertThat(request.at("/messages/2/role").asString()).isEqualTo("tool");
		assertThat(request.at("/messages/2/tool_call_id").asString()).isEqualTo("a");
		assertThat(request.at("/messages/2/content").asString()).isEqualTo("Lan");
		assertThat(request.at("/messages/0").has("tool_calls")).isFalse();
	}

	@Test
	void anEmptyEndIsForTheAgentToJudge() {
		response = answer("stop", "{\"content\":\"\"}");

		assertThat(step(ToolChoice.AUTO, new Message("user", "?")).content()).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "length,CUT_OFF", "content_filter,REFUSED", "error,UNAVAILABLE", "something_new,UNKNOWN_STOP", "'',UNKNOWN_STOP" })
	void neverUsesToolCallsOfAnAnswerThatDidNotEndWell(String finishReason, Reason reason) {
		response = toolCalls(finishReason);

		ModelException failure = catchThrowableOfType(ModelException.class, () -> step(ToolChoice.AUTO, new Message("user", "?")));

		assertThat(failure.getReason()).isEqualTo(reason);
		assertThat(failure.getReply().toolCalls()).isEmpty();
		assertThat(failure.getReply().inputTokens()).isEqualTo(12);
	}

	@ParameterizedTest
	@CsvSource({ "401,REJECTED", "402,REJECTED", "404,REJECTED", "400,REJECTED", "429,RATE_LIMITED", "408,UNAVAILABLE",
			"503,UNAVAILABLE" })
	void explainsAFailedCallWithoutRepeatingItOrLeakingText(int code, Reason reason) {
		status = code;
		response = "{\"error\":{\"message\":\"secret email text " + KEY + "\"}}";

		ModelException failure = failure();

		assertThat(failure.getReason()).isEqualTo(reason);
		assertThat(failure).hasNoCause();
		assertThat(failure.getMessage()).contains(String.valueOf(code)).doesNotContain("secret email text", KEY);
		assertThat(calls).isEqualTo(1);
	}

	@Test
	void findsAnErrorInsideASuccessfulResponse() {
		response = "{\"error\":{\"code\":429,\"message\":\"slow down\"}}";

		assertThat(failure().getReason()).isEqualTo(Reason.RATE_LIMITED);
	}

	@Test
	void reportsCutOffRefusedAndEmptyAnswers() {
		response = answer("length", "{\"content\":\"secret answer\"}");
		ModelException cutOff = failure();
		assertThat(cutOff.getReason()).isEqualTo(Reason.CUT_OFF);
		assertThat(cutOff.getReply()).usingRecursiveComparison()
			.withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
			.isEqualTo(new Reply("", "test/model-2026", 12, 7, new BigDecimal("0.0004"), StopReason.LENGTH, List.of()));

		response = answer("stop", "{\"content\":null,\"refusal\":\"I cannot help\"}");
		assertThat(failure().getReason()).isEqualTo(Reason.REFUSED);

		response = answer("stop", "{\"content\":\"\"}");
		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);
	}

	@Test
	void reportsAnUnreadableResponse() {
		response = "<html>";

		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);
	}

	/** 0: nothing arrives. 20: the answer starts in time and then stops. */
	@ParameterizedTest
	@ValueSource(ints = { 0, 20 })
	void givesUpOnASlowAnswerWithoutRepeatingTheCall(int bytesInTime) {
		response = answer("stop", "{\"content\":\"{}\"}");
		stallAfter = bytesInTime;
		long start = System.nanoTime();

		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);

		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
		assertThat(calls).isEqualTo(1);
	}

	@ParameterizedTest
	@CsvSource({ "request_analysis,test/routing", "skill_selection,test/routing", "email_analysis,test/model",
			"evidence_answer,test/model", "lookup_arguments,test/routing", "lookup_answer,test/routing",
			"agent_step,test/agent", "agent_answer,test/agent", "agent_plan,test/agent", "agent_summary,test/agent",
			"email_ranking,test/agent", "brief_writing,test/agent", "hourly_update,test/agent", "worker_step,test/agent", "worker_findings,test/agent",
			"review_scope,test/routing", "review_pairs,test/agent" })
	void asksTheModelOfThePrompt(String schemaName, String model) {
		response = answer("stop", "{\"content\":\"{}\"}");

		client(KEY).complete(List.of(), schemaName, SCHEMA);

		assertThat(request.at("/model").asString()).isEqualTo(model);
		assertThat(client(KEY).modelId(schemaName)).isEqualTo(model);
	}

	@Test
	void sendsPrivateTextOnlyToAProviderThatKeepsNothing() {
		response = answer("stop", "{\"content\":\"{}\"}");

		client(KEY).complete(List.of(), "lookup_answer", SCHEMA);
		assertThat(request.at("/provider/zdr").asBoolean()).isTrue();
		assertThat(request.at("/provider/data_collection").asString()).isEqualTo("deny");
		assertThat(request.at("/provider/require_parameters").asBoolean()).isTrue();

		// Earlier messages of the conversation can repeat what an email says. An unknown prompt counts as private
		for (String schemaName : List.of("request_analysis", "lookup_arguments", "agent_plan", "agent_step", "agent_summary",
				"agent_answer", "email_ranking", "brief_writing", "hourly_update", "worker_step", "worker_findings", "review_scope", "review_pairs", "something_new")) {
			client(KEY).complete(List.of(), schemaName, SCHEMA);
			assertThat(request.at("/provider/zdr").asBoolean()).isTrue();
		}

		client(KEY).complete(List.of(), "skill_selection", SCHEMA);
		assertThat(request.at("/provider/zdr").isMissingNode()).isTrue();

		status = 404;
		assertThatExceptionOfType(ModelException.class)
			.isThrownBy(() -> client(KEY).complete(List.of(), "lookup_answer", SCHEMA))
			.withMessageContaining("promises to keep no data")
			.satisfies(ex -> assertThat(ex.getReason()).isEqualTo(Reason.REJECTED));
	}

	@Test
	void anOwnModelForEmailChangesOnlyEmail() {
		OpenRouterClient client = new OpenRouterClient("http://localhost", KEY, "test/model", "test/routing",
				"test/email", "test/agent", 500, Duration.ofMillis(300), 5, Duration.ofMillis(200));

		assertThat(client.modelId("email_analysis")).isEqualTo("test/email");
		assertThat(client.modelId("request_analysis")).isEqualTo("test/routing");
		assertThat(client.modelId("evidence_answer")).isEqualTo("test/model");
	}

	@Test
	void neverMovesAFailedCallToAnotherModel() {
		status = 503;
		response = "{}";

		ModelException failure = catchThrowableOfType(ModelException.class,
				() -> client(KEY).complete(List.of(), "request_analysis", SCHEMA));

		assertThat(failure.getReason()).isEqualTo(Reason.UNAVAILABLE);
		assertThat(calls).isEqualTo(1);
		assertThat(request.at("/model").asString()).isEqualTo("test/routing");
	}

	@Test
	void needsAModelOnlyForThePromptThatRuns() {
		response = answer("stop", "{\"content\":\"{}\"}");
		OpenRouterClient client = new OpenRouterClient("http://localhost:" + server.getAddress().getPort(), KEY, "",
				"test/routing", "", "test/agent", 500, Duration.ofMillis(300), 5, Duration.ofMillis(200));

		client.complete(List.of(), "request_analysis", SCHEMA);
		ModelException failure = catchThrowableOfType(ModelException.class,
				() -> client.complete(List.of(), "email_analysis", SCHEMA));

		assertThat(failure.getReason()).isEqualTo(Reason.NOT_CONFIGURED);
		assertThat(failure).hasMessageContaining("OPENROUTER_MODEL");
		assertThat(calls).isEqualTo(1);
	}

	@Test
	void passesTheWaitOfTheProviderOn() {
		status = 429;
		response = "{}";
		assertThat(failure().getRetryAfter()).isNull();

		retryAfter = "12";
		assertThat(failure().getRetryAfter()).isEqualTo(Duration.ofSeconds(12));
	}

	@Test
	void knowsHowLongOneAttemptCanTake() {
		assertThat(client(KEY).longestAttempt()).isEqualTo(Duration.ofMillis(5300));
	}

	private static Reason reasonOf(OpenRouterClient client, String schemaName) {
		return catchThrowableOfType(ModelException.class, () -> client.complete(List.of(), schemaName, SCHEMA)).getReason();
	}

	@Test
	void leavesAModelAloneAfterFiveFailuresAndTriesOnceLater() throws InterruptedException {
		status = 503;
		response = "{}";
		OpenRouterClient client = client(KEY);
		for (int i = 0; i < 5; i++) {
			assertThat(reasonOf(client, "request_analysis")).isEqualTo(Reason.UNAVAILABLE);
		}

		assertThat(reasonOf(client, "request_analysis")).isEqualTo(Reason.CIRCUIT_OPEN);
		assertThat(calls).isEqualTo(5);
		assertThat(reasonOf(client, "answer")).as("another model").isEqualTo(Reason.UNAVAILABLE);

		Thread.sleep(250);
		status = 200;
		response = answer("stop", "{\"content\":\"{}\"}");
		client.complete(List.of(), "request_analysis", SCHEMA);
		client.complete(List.of(), "request_analysis", SCHEMA);
		assertThat(calls).isEqualTo(8);
	}

	@Test
	void aRejectedRequestIsNoReasonForAPause() {
		response = "{}";
		OpenRouterClient client = client(KEY);
		for (int i = 0; i < 12; i++) {
			status = (i % 4 == 3) ? 400 : 503;
			assertThat(reasonOf(client, "answer")).isNotEqualTo(Reason.CIRCUIT_OPEN);
		}
		assertThat(calls).isEqualTo(12);
	}

	@Test
	void doesNotCallWithoutAKey() {
		ModelException failure = catchThrowableOfType(ModelException.class,
				() -> client(" ").complete(List.of(), "answer", SCHEMA));

		assertThat(failure.getReason()).isEqualTo(Reason.NOT_CONFIGURED);
		assertThat(calls).isZero();
	}

}
