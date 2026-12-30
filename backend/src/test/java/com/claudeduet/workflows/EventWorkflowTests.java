package com.claudeduet.workflows;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** From a request for an event to the card. Nothing may be created here. */
@ExtendWith(OutputCaptureExtension.class)
class EventWorkflowTests extends IntegrationTest {

	private static final String EVENT = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,
			"intent":"EMAIL_EVENT","required_capabilities":["gmail","calendar"],"subtasks":[],"known_workflow":"email-event",
			"requires_dynamic_execution":false,"separate_requests":1,"question":"none","recommended_pattern":"WORKFLOW","confidence":0.95}""";

	private static final String ANSWER = EVENT.replace("\"NEW\"", "\"ANSWER\"");

	private static final String FOLLOW_UP = EVENT.replace("\"NEW\"", "\"FOLLOW_UP\"");

	private static final String FROM_LAN = """
			{"keywords":"Alpha","sender":"Lan","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":20}""";

	private static final LocalDate TOMORROW = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);

	private static final String ASK = "Add the Alpha meeting from Lan's email to my calendar";

	private String conversation;

	@BeforeEach
	void anEmail() {
		model.meetings = null;
		browser.signIn(FakeGoogle.ANNA);
		mail("m1", "Alpha", "The Alpha wombat meeting is tomorrow at 14:00 in Room 9.");
	}

	private static void mail(String id, String subject, String text) {
		google.addMessage(id, "Lan <lan@example.com>", subject, Instant.now().minusSeconds(60), text);
	}

	private static String meetings(String start, String timeWords) {
		return JsonMapper.shared()
			.writeValueAsString(Map.of("meetings",
					List.of(Map.ofEntries(Map.entry("email", "E1"), Map.entry("title", "Alpha wombat meeting"),
							Map.entry("date", TOMORROW.toString()), Map.entry("date_words", "tomorrow"), Map.entry("weekday", "none"),
							Map.entry("start", start), Map.entry("end", "none"), Map.entry("time_words", timeWords),
							Map.entry("other_zone", false), Map.entry("location", "Room 9"), Map.entry("change", "NEW"),
							Map.entry("old_date", "none"), Map.entry("old_start", "none")))));
	}

	private JsonNode send(String request, String... answers) {
		model.answer(answers);
		var response = browser.postJson("/api/runs", JsonMapper.shared()
			.writeValueAsString((conversation != null) ? Map.of("request", request, "conversationId", conversation)
					: Map.of("request", request)));
		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode run = JsonMapper.shared().readTree(response.body());
		conversation = run.path("conversationId").asString();
		assertThat(google.createRequests).isEmpty();
		return run;
	}

	private static void assertEnds(JsonNode run, String status, String reason) {
		assertThat(run.path("stopReason").asString()).isEqualTo(reason);
		assertThat(run.path("status").asString()).isEqualTo(status);
		assertThat(run.path("card").isNull()).isEqualTo(!status.equals("WAITING_APPROVAL"));
	}

	@Test
	void preparesAnEventAndWaits(CapturedOutput output) {
		JsonNode run = send(ASK, EVENT, FROM_LAN, meetings("14:00", "at 14:00"));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/route/workflow").asString()).isEqualTo("email-event");
		assertThat(run.at("/card/kind").asString()).isEqualTo("EVENTS");
		assertThat(run.at("/card/recipient").isNull()).isTrue();
		JsonNode event = run.at("/card/events/0");
		assertThat(event.path("title").asString()).isEqualTo("Alpha wombat meeting");
		assertThat(event.path("start").asString()).startsWith(TOMORROW + "T14:00");
		assertThat(event.path("end").asString()).startsWith(TOMORROW + "T15:00");
		assertThat(event.path("endIsDefault").asBoolean()).isTrue();
		assertThat(event.path("location").asString()).isEqualTo("Room 9");
		assertThat(event.path("source").asString()).startsWith("Email from Lan <lan@example.com>, \"Alpha\"");
		assertThat(event.path("sourcePosition").asInt()).isEqualTo(1);
		assertThat(event.path("state").asString()).isEqualTo("PROPOSED");

		assertThat(model.requests).allSatisfy(call -> assertThat(call.path("model").asString()).isEqualTo("test/routing"));
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContain("wombat", "Room 9", "lan@example.com");
	}

	@Test
	void asksForTheTimeAndTakesTheAnswer() {
		JsonNode question = send(ASK, EVENT, FROM_LAN, meetings("none", "none"));
		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).startsWith("What time does \"Alpha wombat meeting\" start on ");

		JsonNode run = send("at 3 pm", ANSWER, meetings("15:00", "at 3 pm"));
		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/card/events/0/start").asString()).startsWith(TOMORROW + "T15:00");
		assertThat(model.prompt(model.requests.size() - 1)).contains("<request>\nat 3 pm\n", "What time does");
	}

	@Test
	void asksWhichEmail() {
		mail("m2", "Alpha lunch", "Alpha lunch on Friday");

		JsonNode question = send(ASK, EVENT, FROM_LAN);

		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).startsWith("Which email has the meeting?\n- ");
	}

	@Test
	void takesTheEmailThatTheRequestDescribes() {
		mail("m2", "Omega lunch", "The Alpha wombat meeting is tomorrow at 14:00 in Room 9.");
		send(ASK, EVENT, FROM_LAN);

		assertThat(send("Add it to my calendar", FOLLOW_UP).path("reply").asString()).startsWith("Which email has the meeting?\n- ");
		JsonNode run = send("Add the lunch from that email to my calendar", FOLLOW_UP, meetings("14:00", "at 14:00"));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/card/events/0/source").asString()).contains("\"Omega lunch\"");

		// The last reply was only about the lunch, but an earlier one named the email that is meant now
		browser.postJson("/api/approvals/" + run.at("/card/id").asString() + "/deny", "");
		JsonNode other = send("Add the Alpha meeting to my calendar", FOLLOW_UP, meetings("14:00", "at 14:00"));
		assertThat(other.at("/card/events/0/source").asString()).contains("\"Alpha\"");
	}

	@Test
	void endsWithoutACard() {
		assertEnds(send(ASK, EVENT, FROM_LAN.replace("Alpha", "Zebra")), "COMPLETED", "NOT_FOUND");
		conversation = null;
		assertEnds(send(ASK, EVENT, FROM_LAN, "{\"meetings\":[]}"), "COMPLETED", "NO_EVENT");
		conversation = null;
		assertEnds(send(ASK, EVENT, FROM_LAN, "no JSON", "no JSON"), "FAILED", "STAGE_FAILED");

		conversation = null;
		google.events.add(Map.of("id", "e1", "status", "confirmed", "summary", "Alpha wombat meeting", "start",
				Map.of("dateTime", TOMORROW + "T09:00:00+07:00"), "end", Map.of("dateTime", TOMORROW + "T10:00:00+07:00")));
		JsonNode there = send(ASK, EVENT, FROM_LAN, meetings("14:00", "at 14:00"));
		assertEnds(there, "COMPLETED", "NO_EVENT");
		assertThat(there.path("reply").asString()).contains("already in your calendar");
	}

	@Test
	void anUnreadableCalendarLeadsToNoEvent() {
		for (int i = 0; i < 25; i++) {
			google.events.add(Map.of("id", "e" + i, "status", "confirmed", "summary", "Busy " + i, "start",
					Map.of("dateTime", TOMORROW + "T09:00:00+07:00"), "end", Map.of("dateTime", TOMORROW + "T10:00:00+07:00")));
		}

		JsonNode run = send(ASK, EVENT, FROM_LAN, meetings("14:00", "at 14:00"));

		assertEnds(run, "FAILED", "RETRIEVAL_FAILED");
		assertThat(run.path("reply").asString()).contains("I could not read all of your calendar");
	}

	@Test
	void withoutThePermissionNothingIsRead() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.GMAIL, FakeGoogle.CALENDAR), "refresh-1");

		assertEnds(send(ASK, EVENT), "FAILED", "CREATING_NOT_ALLOWED");
		assertThat(model.requests).hasSize(1);
	}

	private void alphaIsInTheCalendar(String id, String title, String start) {
		var time = java.time.OffsetDateTime.parse(TOMORROW + "T" + start + ":00+07:00");
		google.addEvent(id, title, time, time.plusMinutes(30), Map.of());
	}

	private static String moves(String start, String words) {
		return meetings(start, words).replace("\"NEW\"", "\"MOVED\"");
	}

	@Test
	void preparesANewTimeForAnEventOfTheCalendar() {
		alphaIsInTheCalendar("e1", "Alpha wombat", "09:00");

		JsonNode run = send(ASK, EVENT, FROM_LAN, moves("14:00", "at 14:00"));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.path("reply").asString()).startsWith("I prepared a new time for an event of your calendar");
		JsonNode event = run.at("/card/events/0");
		assertThat(event.path("kind").asString()).isEqualTo("MOVE");
		assertThat(event.path("title").asString()).isEqualTo("Alpha wombat");
		assertThat(event.path("oldStart").asString()).startsWith(TOMORROW + "T09:00");
		assertThat(event.path("oldEnd").asString()).startsWith(TOMORROW + "T09:30");
		assertThat(event.path("start").asString()).startsWith(TOMORROW + "T14:00");
		assertThat(event.path("end").asString()).as("the length stays").startsWith(TOMORROW + "T14:30");
	}

	@Test
	void asksWhichEventMovesAndTakesTheAnswer() {
		alphaIsInTheCalendar("e1", "Alpha wombat", "09:00");
		alphaIsInTheCalendar("e2", "Alpha lunch", "12:00");
		JsonNode question = send(ASK, EVENT, FROM_LAN, moves("14:00", "at 14:00"));
		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).contains("\"Alpha wombat\"", "\"Alpha lunch\"", "Which one is it?");

		JsonNode run = send("the one at 12:00", ANSWER, moves("14:00", "at 14:00"));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/card/events/0/title").asString()).isEqualTo("Alpha lunch");
		assertThat(model.prompt(model.requests.size() - 1)).as("the model could take 12:00 for the new time").doesNotContain("the one at 12:00");
	}

	@Test
	void agreeingInTheChatOnlyPointsToTheCard() {
		send(ASK, EVENT, FROM_LAN, meetings("14:00", "at 14:00"));

		JsonNode run = send("Yes, create it", FOLLOW_UP);
		assertEnds(run, "COMPLETED", "USE_CARD");
		assertThat(run.path("reply").asString()).contains("Approve and create");

		// The same meeting again gives no second card
		assertEnds(send(ASK, EVENT, FROM_LAN, meetings("14:00", "at 14:00")), "COMPLETED", "USE_CARD");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM approval", Integer.class)).isEqualTo(1);
	}

	@Test
	void changingAnEventInTheCalendarIsDeclined() {
		JsonNode run = send("Move my dentist appointment to 15:00",
				EVENT.replace("EMAIL_EVENT", "NOT_SUPPORTED").replace("email-event", "none").replace("WORKFLOW", "DENY"));

		assertEnds(run, "COMPLETED", "DECLINED");
		assertThat(run.path("reply").asString()).contains("change or delete events in your calendar");
	}

}
