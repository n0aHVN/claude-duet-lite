package com.claudeduet.workflows;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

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

/** From an event that the user describes to the card. Nothing may be created here. */
@ExtendWith(OutputCaptureExtension.class)
class OwnEventWorkflowTests extends IntegrationTest {

	private static final String NEW = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,
			"intent":"OWN_EVENT","required_capabilities":["calendar"],"subtasks":[],"known_workflow":"own-event",
			"requires_dynamic_execution":false,"separate_requests":1,"question":"none","recommended_pattern":"WORKFLOW","confidence":0.95}""";

	private static final String ANSWER = NEW.replace("\"NEW\"", "\"ANSWER\"");

	private static final String FOLLOW_UP = NEW.replace("\"NEW\"", "\"FOLLOW_UP\"");

	private static final String SEARCH = """
			{"keywords":"Sigma","sender":"none","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":20}""";

	private static final LocalDate TOMORROW = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);

	private static final String ASK = "Add wombat lunch tomorrow at 12:00 to my calendar";

	private static final String TWO = "Add wombat lunch tomorrow at 12:00 and gym tomorrow at 18:00 to my calendar";

	private String conversation;

	@BeforeEach
	void signedIn() {
		browser.signIn(FakeGoogle.ANNA);
	}

	/** {@code times} is the start with its words, such as "12:00 at 12:00", or "none". */
	private static Map<String, Object> event(String changes, String title, String day, String times) {
		boolean timed = !times.equals("none");
		return Map.of("changes", changes, "title", title, "date", day.equals("none") ? "none" : TOMORROW.toString(), "date_words", day,
				"weekday", "none", "start", timed ? times.substring(0, 5) : "none", "end", "none", "time_words",
				timed ? times.substring(6) : "none", "location", "none", "kind", "SINGLE");
	}

	@SafeVarargs
	private static String events(Map<String, Object>... events) {
		return JsonMapper.shared().writeValueAsString(Map.of("events", List.of(events)));
	}

	private static final String LUNCH = events(event("none", "wombat lunch", "tomorrow", "12:00 at 12:00"));

	private static final String LUNCH_AND_GYM = events(event("none", "wombat lunch", "tomorrow", "12:00 at 12:00"),
			event("none", "gym", "tomorrow", "18:00 at 18:00"));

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
		assertThat(run.path("stopReason").asString()).as(run.path("reply").asString()).isEqualTo(reason);
		assertThat(run.path("status").asString()).isEqualTo(status);
		assertThat(run.path("card").isNull()).isEqualTo(!status.equals("WAITING_APPROVAL"));
	}

	private static List<String> onCard(JsonNode run) {
		return run.at("/card/events")
			.valueStream()
			.map(event -> event.path("title").asString() + " " + event.path("start").asString().substring(11, 16) + "-"
					+ event.path("end").asString().substring(11, 16))
			.toList();
	}

	private String state(JsonNode run) {
		return jdbc.queryForObject("SELECT state FROM approval WHERE id = ?::uuid", String.class, run.at("/card/id").asString());
	}

	private static void inTheCalendar(String id, String title, String start, String end) {
		google.events.add(Map.of("id", id, "status", "confirmed", "summary", title, "start",
				Map.of("dateTime", TOMORROW + "T" + start + ":00+07:00"), "end", Map.of("dateTime", TOMORROW + "T" + end + ":00+07:00")));
	}

	@Test
	void preparesTheDescribedEventAndWaits(CapturedOutput output) {
		inTheCalendar("e1", "Dentist", "12:30", "13:30");

		JsonNode run = send(ASK, NEW, LUNCH);

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/route/workflow").asString()).isEqualTo("own-event");
		assertThat(run.path("sources").isEmpty()).isTrue();
		assertThat(onCard(run)).containsExactly("Wombat lunch 12:00-13:00");
		JsonNode event = run.at("/card/events/0");
		assertThat(event.path("endIsDefault").asBoolean()).isTrue();
		assertThat(event.path("source").isNull()).isTrue();
		assertThat(event.path("description").asString()).startsWith("From your message in the chat, ");
		assertThat(event.at("/overlaps/0/title").asString()).isEqualTo("Dentist");
		assertThat(model.requests).allSatisfy(call -> assertThat(call.path("model").asString()).isEqualTo("test/routing"));
		assertThat(google.reads).noneMatch(uri -> uri.toString().contains("messages"));
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContainIgnoringCase("wombat");
	}

	@Test
	void theApprovedEventIsCreatedOnceAndAnUntickedOneNever() {
		JsonNode run = send(TWO, NEW, LUNCH_AND_GYM);
		assertThat(onCard(run)).containsExactly("Wombat lunch 12:00-13:00", "Gym 18:00-19:00");

		String approval = JsonMapper.shared()
			.writeValueAsString(Map.of("events", List.of(Map.of("position", 1, "title", "Wombat lunch", "start", TOMORROW + "T12:00", "end",
					TOMORROW + "T12:30", "location", ""))));
		for (int press = 0; press < 2; press++) {
			browser.postJson("/api/approvals/" + run.at("/card/id").asString() + "/approve", approval);
		}

		assertThat(google.created).singleElement().satisfies(event -> {
			assertThat(event.path("summary").asString()).isEqualTo("Wombat lunch");
			assertThat(event.path("attendees").isMissingNode()).isTrue();
		});
	}

	@Test
	void asksForWhatIsMissingAndTakesTheAnswer() {
		// An empty mailbox: no email fits
		JsonNode question = send("Add wombat lunch to my calendar", NEW, events(event("none", "wombat lunch", "none", "none")), SEARCH);
		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).isEqualTo("When is \"Wombat lunch\"? Tell me the day and the start.");

		JsonNode start = send("tomorrow", ANSWER, events(event("none", "wombat lunch", "tomorrow", "none")));
		assertThat(start.path("reply").asString()).startsWith("What time does \"Wombat lunch\" start on ");

		JsonNode run = send("at 12:00", ANSWER, LUNCH);
		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(model.prompt(model.requests.size() - 1)).contains("- Add wombat lunch to my calendar\n- tomorrow\n")
			.doesNotContain("When is", "What time does");
	}

	@Test
	void anAnswerWithoutADayIsNotSearchedInTheMailbox() {
		send("Add wombat lunch to my calendar", NEW, events(event("none", "wombat lunch", "none", "none")), SEARCH);
		int before = model.requests.size();

		assertEnds(send("I do not know yet", ANSWER, events(event("none", "wombat lunch", "none", "none"))), "COMPLETED", "HANDED_OVER");
		assertThat(model.requests).hasSize(before + 2);
	}

	private static String sigma(String start, String words) {
		return JsonMapper.shared()
			.writeValueAsString(Map.of("meetings",
					List.of(Map.ofEntries(Map.entry("email", "E1"), Map.entry("title", "Sigma meeting"),
							Map.entry("date", start.equals("none") ? "none" : TOMORROW.toString()),
							Map.entry("date_words", start.equals("none") ? "none" : "tomorrow"), Map.entry("weekday", "none"),
							Map.entry("start", start), Map.entry("end", "none"), Map.entry("time_words", words),
							Map.entry("other_zone", false), Map.entry("location", "none"), Map.entry("change", "NEW"),
							Map.entry("old_date", "none"), Map.entry("old_start", "none")))));
	}

	private static final String ADD_SIGMA = events(event("none", "Sigma meeting", "none", "none"));

	private static void mail(String id, String subject, String text) {
		google.addMessage(id, "Lan <lan@example.com>", subject, Instant.now().minusSeconds(60), text);
	}

	@Test
	void anEmailThatFitsComesFirst() {
		mail("m1", "Sigma", "The secret Sigma meeting is tomorrow at 14:00.");

		model.meetings = sigma("14:00", "at 14:00");
		JsonNode run = send("Add the Sigma meeting to my calendar", NEW, ADD_SIGMA, SEARCH);
		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/card/events/0/source").asString()).startsWith("Email from Lan <lan@example.com>, \"Sigma\"");

		conversation = null;
		model.meetings = sigma("none", "none");
		JsonNode question = send("Add the Sigma meeting to my calendar", NEW, ADD_SIGMA, SEARCH);
		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.at("/sources/0/line").asString()).contains("Lan", "\"Sigma\"");
		assertThat(model.requests).filteredOn(call -> call.at("/response_format/json_schema/name").asString().equals("own_event_reading"))
			.isNotEmpty()
			.allSatisfy(call -> assertThat(call.toString()).doesNotContain("secret", "lan@example.com"));
	}

	@Test
	void severalEmailsAreAskedAboutAndAnUnreadableMailboxOrAnEmailWithoutAMeetingIsNotUsed() {
		mail("m1", "Sigma", "The Sigma report.");
		JsonNode none = send("Add the Sigma meeting to my calendar", NEW, ADD_SIGMA, SEARCH);
		assertThat(none.path("reply").asString()).startsWith("When is \"Sigma meeting\"?");

		conversation = null;
		mail("m2", "Sigma again", "The Sigma report.");
		JsonNode several = send("Add the Sigma meeting to my calendar", NEW, ADD_SIGMA, SEARCH);
		assertThat(several.path("reply").asString()).startsWith("Which email has the meeting?\n- ");

		conversation = null;
		JsonNode unreadable = send("Add the Sigma meeting to my calendar", NEW, ADD_SIGMA, "no JSON", "no JSON");
		assertThat(unreadable.path("reply").asString()).startsWith("When is \"Sigma meeting\"?");
	}

	@Test
	void aClearEventIsOnTheCardAndTheOtherOneIsAskedFor() {
		JsonNode run = send("Add wombat lunch tomorrow at 12:00 and gym", NEW,
				events(event("none", "wombat lunch", "tomorrow", "12:00 at 12:00"), event("none", "gym", "none", "none")));

		assertThat(onCard(run)).containsExactly("Wombat lunch 12:00-13:00");
		assertThat(run.path("reply").asString()).endsWith("When is \"Gym\"? Tell me the day and the start.");

		// The answer completes the message of the card, and the model lists lunch again
		JsonNode gym = send("tomorrow at 18:00", FOLLOW_UP, LUNCH_AND_GYM);
		assertThat(model.prompt(model.requests.size() - 1)).contains("- Add wombat lunch tomorrow at 12:00 and gym\n");
		assertThat(onCard(gym)).containsExactly("Gym 18:00-19:00");
		assertThat(state(run)).isEqualTo("WAITING");
	}

	@Test
	void atMostFiveEventsAreOnACard() {
		@SuppressWarnings("unchecked")
		Map<String, Object>[] six = IntStream.range(0, 6)
			.mapToObj(i -> event("none", "gym " + i, "tomorrow", "1" + i + ":00 at 1" + i + ":00"))
			.toArray(Map[]::new);
		String request = "Add tomorrow: " + String.join(", ", Stream.of(six).map(one -> one.get("title") + " " + one.get("time_words")).toList());

		JsonNode run = send(request, NEW, events(six));

		assertThat(run.at("/card/events").size()).isEqualTo(5);
		assertThat(run.path("reply").asString()).contains("I also found \"Gym 5\"");
	}

	@Test
	void endsWithoutACard() {
		Map<String, Object> weekly = new java.util.HashMap<>(event("none", "wombat lunch", "tomorrow", "12:00 at 12:00"));
		weekly.put("kind", "REPEATED");
		JsonNode repeated = send(ASK, NEW, events(weekly));
		assertEnds(repeated, "COMPLETED", "NO_EVENT");
		assertThat(repeated.path("reply").asString()).contains("not a repeated one");
		weekly.put("kind", "ALL_DAY");
		assertThat(send(ASK, NEW, events(weekly)).path("reply").asString()).contains("not one for a whole day");

		conversation = null;
		assertEnds(send("Add something to my calendar", NEW, "{\"events\":[]}"), "COMPLETED", "HANDED_OVER");
		conversation = null;
		assertThat(send("Add an event tomorrow at 12:00", NEW, events(event("none", "none", "tomorrow", "12:00 at 12:00"))).path("reply")
			.asString()).startsWith("What should I call the event on ");
		conversation = null;
		assertEnds(send(ASK, NEW, "no JSON", "no JSON"), "FAILED", "STAGE_FAILED");
		conversation = null;
		assertThat(send("Add wombat lunch today at 00:00", NEW, events(event("none", "wombat lunch", "today", "00:00 at 00:00"))).path("reply")
			.asString()).contains("already over");
		conversation = null;
		inTheCalendar("e1", "Wombat lunch", "09:00", "10:00");
		assertThat(send(ASK, NEW, LUNCH).path("reply").asString()).contains("already in your calendar");
	}

	@Test
	void withoutThePermissionNothingIsRead() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.GMAIL, FakeGoogle.CALENDAR), "refresh-1");

		assertEnds(send(ASK, NEW), "FAILED", "CREATING_NOT_ALLOWED");
		assertThat(model.requests).hasSize(1);
	}

	@Test
	void aCorrectionReplacesTheCard() {
		JsonNode old = send(TWO, NEW, LUNCH_AND_GYM);

		JsonNode run = send("make lunch 13:00 instead", FOLLOW_UP, events(event("W1", "none", "none", "13:00 13:00")));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(onCard(run)).containsExactly("Wombat lunch 13:00-14:00", "Gym 18:00-19:00");
		assertThat(run.at("/card/replaces").asString()).isEqualTo(old.at("/card/id").asString());
		assertThat(state(old)).isEqualTo("REPLACED");
		assertThat(model.prompt(0)).contains("<waiting_card>none</waiting_card>");
		assertThat(model.prompt(2)).contains("<waiting_card>events from the user's message</waiting_card>");

		JsonNode dinner = send("Also add dinner tomorrow at 20:00", FOLLOW_UP, events(event("none", "dinner", "tomorrow", "20:00 at 20:00")));
		assertThat(onCard(dinner)).containsExactly("Dinner 20:00-21:00");
		assertThat(state(run)).isEqualTo("WAITING");
	}

	@Test
	void anUnclearOrImpossibleCorrectionLeavesTheCard() {
		JsonNode card = send(TWO, NEW, LUNCH_AND_GYM);

		JsonNode which = send("make it 13:00", FOLLOW_UP, events(event("unclear", "none", "none", "13:00 13:00")));
		assertEnds(which, "COMPLETED", "HANDED_OVER");
		assertThat(which.path("reply").asString()).startsWith("Which event should I change?").contains("\n- Gym, ");
		JsonNode over = send("move lunch to today at 00:00", FOLLOW_UP, events(event("W1", "none", "today", "00:00 at 00:00")));
		assertThat(over.path("reply").asString()).contains("already over", "The card stays as it was.");
		JsonNode invented = send("make lunch later", FOLLOW_UP, events(event("W1", "none", "none", "13:00 at 13:00")));
		assertThat(invented.path("reply").asString()).startsWith("I did not understand the new day or time.");
		assertEnds(send("Yes, create it", FOLLOW_UP, "{\"events\":[]}"), "COMPLETED", "USE_CARD");

		assertThat(state(card)).isEqualTo("WAITING");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM approval", Integer.class)).isEqualTo(1);
	}

	@Test
	void withOneWaitingEventItIsTheOneThatIsMeant() {
		send(ASK, NEW, LUNCH);

		assertThat(onCard(send("make it 13:00", FOLLOW_UP, events(event("unclear", "none", "none", "13:00 13:00")))))
			.containsExactly("Wombat lunch 13:00-14:00");
	}

	@Test
	void afterTheDecisionNothingIsCorrected() {
		JsonNode card = send(ASK, NEW, LUNCH);
		browser.postJson("/api/approvals/" + card.at("/card/id").asString() + "/deny", "");

		JsonNode run = send("make it 13:00", FOLLOW_UP, events(event("unclear", "none", "none", "13:00 13:00")));

		assertEnds(run, "COMPLETED", "NO_EVENT");
		assertThat(run.path("reply").asString()).startsWith("No event of yours waits for approval any more");
	}

}
