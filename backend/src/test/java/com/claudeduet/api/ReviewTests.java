package com.claudeduet.api;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.claudeduet.llm.ModelClient;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/** A review with two workers, from the request to the saved run. */
@ExtendWith(OutputCaptureExtension.class)
class ReviewTests extends IntegrationTest {

	private static final String ROUTE = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":true,"source_clear":true,"intent":"MULTI_SOURCE_REVIEW",
			"required_capabilities":["gmail","calendar"],"subtasks":[{"name":"read emails","capability":"gmail","independent":true},
			{"name":"read events","capability":"calendar","independent":true}],"known_workflow":"none","requires_dynamic_execution":false,
			"separate_requests":1,"question":"none","recommended_pattern":"MULTI_AGENT","confidence":0.95}""";

	private static final String SCOPE = """
			{"language":"en","topic":"Wombat","emails_from":"none","emails_to":"none","events_from":"none","events_to":"none"}""";

	private static final String PAIRS = """
			{"pairs":[{"email":"E1","event":"C1","about":"TIME","relation":"DISAGREE"}]}""";

	/** Route, scope, three of the Email Worker, one of the Calendar Worker, pairs. */
	private static final int CALLS = 7;

	private static final ZonedDateTime NOW = ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).truncatedTo(ChronoUnit.HOURS);

	@MockitoSpyBean
	private ModelClient client;

	private final AtomicInteger calls = new AtomicInteger();

	/** The call at which the process stops, or 0. */
	private volatile int stopAt;

	@BeforeEach
	void aMeetingWithTwoTimes() {
		calls.set(0);
		stopAt = 0;
		doAnswer(call -> {
			if (calls.incrementAndGet() == stopAt) {
				calls.decrementAndGet();
				throw new Stopped();
			}
			return call.callRealMethod();
		}).when(client).complete(any(ModelClient.Request.class));
		browser.signIn(FakeGoogle.ANNA);
		google.addMessage("m1", "Lan <lan@example.com>", "Wombat", NOW.minusHours(5).toInstant(), "The wombat meeting moves to 15:00.");
		google.addEvent("e1", "Wombat review", NOW.plusHours(20).toOffsetDateTime(), NOW.plusHours(21).toOffsetDateTime(),
				Map.of("updated", "2026-12-23T03:00:00.000Z"));
	}

	private static final class Stopped extends Error {
	}

	private static String finding(String statement, String quote) {
		return "{\"findings\":[{\"quotes\":[" + quote + "],\"statement\":\"" + statement
				+ "\",\"source_labels\":[\"S1\"],\"uncertain\":false}]}";
	}

	private void emailWorkerFinds() {
		model.askFor("gmail_get_message {\"message_id\":\"S1\"}");
		model.answer("DONE", finding("Lan moves the wombat meeting to 15:00", "{\"source_label\":\"S1\",\"quote\":\"moves to 15:00\"}"));
		model.forWorker("gmail_search_messages");
	}

	private void calendarWorkerSays(String answer) {
		model.answer(answer);
		model.forWorker("calendar_list_events");
	}

	private void bothFind() {
		emailWorkerFinds();
		calendarWorkerSays(finding("The wombat review is planned", ""));
	}

	private JsonNode send(String request, String conversation) {
		var response = browser.postJson("/api/runs", JsonMapper.shared()
			.writeValueAsString((conversation != null) ? Map.of("request", request, "conversationId", conversation)
					: Map.of("request", request)));
		assertThat(response.statusCode()).isEqualTo(200);
		return JsonMapper.shared().readTree(response.body());
	}

	private JsonNode review(String... answers) {
		model.answer(ROUTE);
		model.answer(answers);
		return send("Go through my emails and my calendar for Wombat separately and compare", null);
	}

	private JsonNode latest() {
		return JsonMapper.shared().readTree(browser.get("/api/conversations/latest").body());
	}

	private static List<String> ends(JsonNode run) {
		return List.of(run.path("status").asString(), run.path("stopReason").asString());
	}

	@Test
	void showsBothTimesAndLeavesTheChoiceToTheUser(CapturedOutput output) {
		bothFind();
		JsonNode run = review(SCOPE, PAIRS);

		assertThat(ends(run)).containsExactly("COMPLETED", "ANSWERED");
		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("MULTI_AGENT");
		assertThat(run.path("reply").asString()).contains("Topic: Wombat", "- Time of \"Wombat review\". Email from Lan, ",
				"Lan moves the wombat meeting to 15:00 [1]", "Calendar, last changed 23/12 10:00: ", "I did not choose");
		assertThat(run.at("/sources/0/line").asString()).startsWith("Email from Lan");
		assertThat(run.at("/sources/1/line").asString()).startsWith("Event \"Wombat review\"");
		assertThat(jdbc.queryForList("SELECT position || ' ' || source_id FROM evidence ORDER BY position", String.class))
			.containsExactly("1 gmail:m1", "2 calendar:e1");
		assertThat(jdbc.queryForList("SELECT position FROM evidence_passage", Integer.class)).containsExactly(1);
		assertThat(jdbc.queryForMap("SELECT name, outcome, sanitized_args->>'about' AS about, sanitized_args->>'email_source' AS email,"
				+ " sanitized_args->>'event_source' AS event FROM span WHERE type = 'REVIEW'"))
			.isEqualTo(Map.of("name", "disagreement", "outcome", "LEFT_TO_USER", "about", "TIME", "email", "1", "event", "2"));
		assertThat(calls).hasValue(CALLS);

		assertThat(run.path("workers").toString()).matches("""
				\\[\\{"name":"EMAIL","status":"COMPLETED","reason":null,"read":1,"findings":1,"seconds":\\d+},\
				\\{"name":"CALENDAR","status":"COMPLETED","reason":null,"read":1,"findings":1,"seconds":\\d+}]""");
		assertThat(latest().at("/messages/0/workers")).isEqualTo(run.path("workers"));

		assertThat(jdbc.queryForList("SELECT sanitized_args::text FROM span", String.class).toString()).doesNotContain("ombat", "Lan",
				"example.com", "m1");
		assertThat(output.getAll()).doesNotContain("ombat", "lan@example.com");
	}

	@Test
	void theNextQuestionCanBeAboutAnEmailOfTheReport() {
		bothFind();
		String conversation = review(SCOPE, PAIRS).path("conversationId").asString();
		model.answer(ROUTE.replace("\"NEW\"", "\"FOLLOW_UP\"").replace("\"refers_to\":[],\"details\":[],\"present_state\":true",
				"\"refers_to\":[\"S1\"],\"details\":[\"CONTENT\"],\"present_state\":false").replaceFirst("(?s)\"subtasks\":\\[.*?}],", "\"subtasks\":[],"));
		model.askFor("gmail_get_message {\"message_id\":\"S1\"}");
		model.answer("DONE", """
				{"quotes":[{"source_label":"S1","quote":"moves to 15:00"}],"status":"answered","answer":"It moves to 15:00.","source_labels":["S1"],"question":"none"}""");

		JsonNode run = send("What does that email say?", conversation);

		assertThat(run.path("reply").asString()).isEqualTo("It moves to 15:00.");
		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("SINGLE_AGENT");
		assertThat(run.path("workers")).as("only a review has workers").isEmpty();
		assertThat(latest().at("/messages/0/workers")).hasSize(2);
		assertThat(latest().at("/messages/1/workers")).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 2, CALLS })
	void anInterruptedReviewGoesOn(int call) {
		bothFind();
		stopAt = call;
		model.answer(ROUTE, SCOPE, PAIRS);
		assertThat(browser.postJson("/api/runs", "{\"request\":\"Compare my emails and calendar\"}").statusCode()).isEqualTo(500);
		stopAt = 0;
		assertThat(latest().at("/messages/0/canContinue").asBoolean()).isTrue();

		var response = browser.sendWithCsrf("POST",
				"/api/runs/" + jdbc.queryForObject("SELECT id::text FROM run", String.class) + "/resume");
		JsonNode run = JsonMapper.shared().readTree(response.body());

		assertThat(ends(run)).containsExactly("COMPLETED", "ANSWERED");
		assertThat(run.path("reply").asString()).contains("I did not choose");
		assertThat(run.path("workers")).as("one line for each worker, also after a second start").hasSize(2);
		assertThat(calls).as("no finished call is made again").hasValue(CALLS);
	}

	@Test
	void aWrongScopeIsCorrectedOnceAndNeverGuessed() {
		String wrong = SCOPE.replace("Wombat", "everything about the wombat");
		assertThat(ends(review(wrong, wrong))).containsExactly("FAILED", "STAGE_FAILED");
		assertThat(google.reads).isEmpty();
	}

	@Test
	void oneFailedWorkerLeavesTheOtherHalf() {
		emailWorkerFinds();
		calendarWorkerSays("no JSON");
		JsonNode run = review(SCOPE);

		assertThat(ends(run)).containsExactly("PARTIAL", "WORKER_FAILED");
		assertThat(run.path("reply").asString()).contains("Lan moves the wombat meeting to 15:00 [1]", "the calendar helper failed",
				"Not compared, because one helper failed").doesNotContain("calendar agree", "No disagreement");
		assertThat(run.at("/workers/1/status").asString()).isEqualTo("FAILED");
		assertThat(run.at("/workers/1/reason").asString()).isIn("MODEL_FAILED", "INVALID_OUTPUT");
	}

	@Test
	void aSourceWithoutPermissionIsNamed() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.CALENDAR), "refresh-1");
		calendarWorkerSays(finding("The wombat review is planned", ""));
		JsonNode run = review(SCOPE);

		assertThat(ends(run)).containsExactly("PARTIAL", "WORKER_FAILED");
		assertThat(run.path("reply").asString()).contains("the email helper failed, it could not read its source", "\"Wombat review\" [1]");
	}

	@Test
	void findingsThatCannotBeProvenAreNotShown() {
		model.askFor("gmail_get_message {\"message_id\":\"S1\"}");
		model.answer("DONE", finding("The wombat meeting is cancelled", "{\"source_label\":\"S1\",\"quote\":\"is cancelled\"}"));
		model.forWorker("gmail_search_messages");
		calendarWorkerSays(finding("The wombat review is planned", ""));
		JsonNode run = review(SCOPE);

		assertThat(ends(run)).containsExactly("PARTIAL", "WORKER_FAILED");
		assertThat(run.path("reply").asString()).contains("none of its findings could be proven").doesNotContain("cancelled");
	}

	@Test
	void bothFailedGivesNoReport() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile"), "refresh-1");
		JsonNode run = review(SCOPE);

		assertThat(ends(run)).containsExactly("FAILED", "WORKER_FAILED");
		assertThat(run.path("reply").asString()).contains("The email helper did not finish", "The calendar helper did not finish")
			.doesNotContain("Days:");
		assertThat(run.path("sources")).isEmpty();
	}

	@Test
	void withoutAComparisonTheFindingsAreStillShown() {
		bothFind();
		String wrong = PAIRS.replace("E1", "E7");
		JsonNode run = review(SCOPE, wrong, wrong);

		assertThat(ends(run)).containsExactly("PARTIAL", "NOT_COMPARED");
		assertThat(run.path("reply").asString()).contains("to 15:00 [1]", "Not compared, because this step failed");
	}

	@Test
	void nothingFoundIsAnAnswer() {
		calendarWorkerSays("{\"findings\":[]}");
		model.answer("DONE");
		model.forWorker("gmail_search_messages");
		google.messages.clear();
		JsonNode run = review(SCOPE);

		assertThat(ends(run)).containsExactly("COMPLETED", "NOT_FOUND");
		assertThat(run.path("reply").asString()).contains("Emails\n- Nothing found", "Calendar\n- Nothing found");
		assertThat(run.path("sources")).isEmpty();
	}

}
