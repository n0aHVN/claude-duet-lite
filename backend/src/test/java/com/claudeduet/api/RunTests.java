package com.claudeduet.api;

import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeModel;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class RunTests extends IntegrationTest {

	private static final String INVESTIGATION = """
			{"intent":"MEETING_INVESTIGATION","required_capabilities":["gmail","calendar"],"subtasks":[],
			"known_workflow":"none","requires_dynamic_execution":true,"separate_requests":1,"question":"none",
			"recommended_pattern":"SINGLE_AGENT","confidence":0.91}""";

	private static final String UNSURE = INVESTIGATION.replace("0.91", "0.52")
		.replace("\"question\":\"none\"", "\"question\":\"Which Alpha meeting?\"");

	private static final String SEND_MAIL = INVESTIGATION.replace("MEETING_INVESTIGATION", "NOT_SUPPORTED")
		.replace("SINGLE_AGENT", "DENY");

	private static final String BRIEF = INVESTIGATION.replace("MEETING_INVESTIGATION", "DAILY_BRIEF")
		.replace("\"known_workflow\":\"none\"", "\"known_workflow\":\"daily-brief\"");

	@BeforeEach
	void signIn() {
		browser.signIn(FakeGoogle.ANNA);
	}

	private JsonNode start(String request, String previousRunId) {
		var response = post(request, previousRunId);
		assertThat(response.statusCode()).isEqualTo(200);
		return JsonMapper.shared().readTree(response.body());
	}

	private HttpResponse<String> post(String request, String previousRunId) {
		Map<String, Object> body = new HashMap<>();
		body.put("request", request);
		body.put("previousRunId", previousRunId);
		return browser.postJson("/api/runs", JsonMapper.shared().writeValueAsString(body));
	}

	private void assertRejected(HttpResponse<String> response, String code) {
		assertThat(response.statusCode()).isEqualTo(400);
		assertThat(response.body()).isEqualTo("{\"code\":\"" + code + "\"}");
		assertThat(model.requests).isEmpty();
	}

	@Test
	void endsWithAQuestionWhenConfidenceIsLow() {
		model.answer(UNSURE);

		JsonNode run = start("Why was the Project Alpha meeting moved?", null);

		assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(run.path("stopReason").asString()).isEqualTo("CLARIFICATION_ASKED");
		assertThat(run.path("reply").asString()).isEqualTo("Which Alpha meeting?");
		assertThat(run.at("/route/recommendedPattern").asString()).isEqualTo("SINGLE_AGENT");
		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("CLARIFY");
		assertThat(run.at("/route/confidence").asDouble()).isEqualTo(0.52);
		assertThat(run.at("/route/reason").asString()).isEqualTo("Confidence 0.52 is below 0.7");

		Map<String, Object> stored = jdbc.queryForMap("""
				SELECT r.status, r.stop_reason, r.reply, r.tokens, r.finished_at, d.selected_pattern, d.reason
				FROM run r JOIN route_decision d ON d.run_id = r.id""");
		assertThat(stored).containsEntry("status", "COMPLETED")
			.containsEntry("reply", "Which Alpha meeting?")
			.containsEntry("tokens", 120)
			.containsEntry("selected_pattern", "CLARIFY")
			.containsEntry("reason", "Confidence 0.52 is below 0.7");
		assertThat(stored.get("finished_at")).isNotNull();
		assertThat(count("span")).isOne();
	}

	@Test
	void endsAlsoWhenTheQuestionHoldsACharacterThatCannotBeStored() {
		model.answer(UNSURE.replace("Which Alpha", "Which \\u0000Alpha"));

		assertThat(start("Why was it moved?", null).path("reply").asString()).isEqualTo("Which Alpha meeting?");
	}

	@Test
	void theAnswerStartsANewRunThatKnowsTheOriginalRequest() {
		model.answer(UNSURE, UNSURE.replace("Which Alpha meeting?", "Which week?"), INVESTIGATION);
		String first = start("Why was the Alpha meeting moved?", null).path("id").asString();

		String second = start("The planning one", first).path("id").asString();
		start("This week", second);

		assertThat(model.prompt(0)).contains("<earlier_messages>\nnone\n");
		assertThat(model.prompt(2)).contains("""
				User: Why was the Alpha meeting moved?
				Assistant: Which Alpha meeting?
				User: The planning one
				Assistant: Which week?""", "<request>\nThis week\n</request>");
		assertThat(jdbc.queryForObject("SELECT previous_run_id FROM run WHERE request = 'This week'", UUID.class))
			.isEqualTo(UUID.fromString(second));
		assertThat(count("run")).isEqualTo(3);
	}

	@Test
	void aLongConversationKeepsTheOriginalRequestAndTheNewestQuestions() {
		String id = null;
		for (int i = 0; i < 7; i++) {
			model.answer(UNSURE);
			id = start("request-" + i, id).path("id").asString();
		}

		assertThat(model.prompt(6)).contains("User: request-0", "User: request-2", "User: request-5")
			.doesNotContain("User: request-1");
	}

	@Test
	void declinesWhatTheAppNeverDoes() {
		model.answer(SEND_MAIL);

		JsonNode run = start("Send Lan an email saying yes", null);

		assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(run.path("stopReason").asString()).isEqualTo("DECLINED");
		assertThat(run.path("reply").asString()).contains("never send");
		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("DENY");
	}

	@Test
	void recordsTheRouteOfAPatternThatIsNotBuiltYet() {
		model.answer(BRIEF);

		JsonNode run = start("Prepare my daily brief", null);

		assertThat(run.path("status").asString()).isEqualTo("FAILED");
		assertThat(run.path("stopReason").asString()).isEqualTo("PATTERN_NOT_AVAILABLE");
		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("WORKFLOW");
		assertThat(run.at("/route/workflow").asString()).isEqualTo("daily-brief");
	}

	@Test
	void asksTheUserWhenTheDescriptionIsInvalidTwice() {
		model.answer("not JSON", "still not JSON");

		JsonNode run = start("Prepare my daily brief", null);

		assertThat(run.path("stopReason").asString()).isEqualTo("CLARIFICATION_ASKED");
		assertThat(run.at("/route/recommendedPattern").isNull()).isTrue();
		assertThat(model.requests).hasSize(2);
		assertThat(jdbc.queryForObject("SELECT tokens FROM run", Integer.class)).isEqualTo(240);
	}

	@ParameterizedTest
	@CsvSource({ "429,429,4", "503,503,4", "402,credit,1" })
	void reportsWhyTheModelFailed(int status, String cause, int tries) {
		model.status = status;

		JsonNode run = start("Prepare my daily brief", null);

		assertThat(run.path("status").asString()).isEqualTo("FAILED");
		assertThat(run.path("stopReason").asString()).isEqualTo("MODEL_FAILED");
		assertThat(run.path("reply").asString()).contains(cause);
		assertThat(run.path("route").isNull()).isTrue();
		assertThat(model.requests).hasSize(tries)
			.allSatisfy(request -> assertThat(request.path("model").asString()).isEqualTo("test/routing"));
		assertThat(jdbc.queryForList("SELECT outcome FROM span", String.class)).hasSize(tries).containsOnly("FAILED");
		assertThat(jdbc.queryForList("SELECT sanitized_args::jsonb ->> 'model' FROM span", String.class))
			.containsOnly("test/routing");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"request\":\"\"}", "{\"request\":\"   \"}", "{}", "not JSON",
			"{\"request\":\"x\\u0000y\"}",
			"{\"request\":\"x\",\"previousRunId\":\"not an ID\"}" })
	void rejectsAnUnusableRequestBeforeAnyModelCall(String body) {
		assertRejected(browser.postJson("/api/runs", body), "INVALID_REQUEST");
		assertThat(count("run")).isZero();
	}

	@Test
	void limitsTheLengthOfARequest() {
		assertRejected(post("x".repeat(2001), null), "INVALID_REQUEST");
		assertThat(count("run")).isZero();

		model.answer(BRIEF);
		assertThat(post("x".repeat(2000), null).statusCode()).isEqualTo(200);
	}

	@Test
	void rejectsAPreviousRunThatIsUnknownOrNotAQuestion() {
		model.answer(BRIEF);
		String notAQuestion = start("Prepare my daily brief", null).path("id").asString();
		model.requests.clear();

		assertRejected(post("Yes", UUID.randomUUID().toString()), "INVALID_PREVIOUS_RUN");
		assertRejected(post("Yes", notAQuestion), "INVALID_PREVIOUS_RUN");
		assertThat(count("run")).isOne();
	}

	@Test
	void rejectsAQuestionOfAnotherUser() {
		UUID ben = UUID.randomUUID();
		UUID question = UUID.randomUUID();
		jdbc.update("INSERT INTO app_user VALUES (?, 'subject-ben', 'ben@example.com', now())", ben);
		jdbc.update("""
				INSERT INTO run (id, user_id, request, status, stop_reason, reply, started_at)
				VALUES (?, ?, 'Private', 'COMPLETED', 'CLARIFICATION_ASKED', 'Which one?', now())""", question, ben);

		assertRejected(post("Yes", question.toString()), "INVALID_PREVIOUS_RUN");
	}

	@Test
	void needsASessionAndTheCsrfToken() {
		String body = "{\"request\":\"Prepare my daily brief\"}";

		assertThat(browser.send("POST", "/api/runs", null, body).statusCode()).isEqualTo(403);
		browser.cookie = null;
		assertThat(browser.send("POST", "/api/runs", null, body).statusCode()).isEqualTo(401);
		assertThat(model.requests).isEmpty();
	}

	@Test
	void writesNoRequestTextOrKeyToTheLog(CapturedOutput output) {
		model.answer("not JSON", "still not JSON");
		start("Zebra secret request", null);
		model.status = 503;
		start("Zebra secret request", null);
		post("Zebra secret request" + "x".repeat(2000), null);

		assertThat(output.getAll()).doesNotContain("Zebra", FakeModel.KEY);
	}

}
