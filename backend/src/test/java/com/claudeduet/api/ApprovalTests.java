package com.claudeduet.api;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** The buttons of a card, from the request of the browser to the email. */
@ExtendWith(OutputCaptureExtension.class)
class ApprovalTests extends IntegrationTest {

	private static final String REPLY = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,
			"intent":"EMAIL_REPLY","required_capabilities":["gmail"],"subtasks":[],"known_workflow":"email-reply",
			"requires_dynamic_execution":false,"separate_requests":1,"question":"none","recommended_pattern":"WORKFLOW","confidence":0.95}""";

	private static final String SEARCH = """
			{"keywords":"Alpha","sender":"none","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":1}""";

	private String id;

	private String conversation;

	@BeforeEach
	void aCardWaits() {
		browser.signIn(FakeGoogle.ANNA);
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", Instant.now().minusSeconds(3600), "Alpha moves to 22:00");
		model.answer(REPLY, SEARCH, "{\"action\":\"WRITE\",\"text\":\"I can join.\"}");
		JsonNode run = json(browser.postJson("/api/runs", "{\"request\":\"Reply to Alpha that I can join\"}").body());
		id = run.at("/card/id").asString();
		conversation = run.path("conversationId").asString();
	}

	private static JsonNode json(String body) {
		return JsonMapper.shared().readTree(body);
	}

	private HttpResponse<String> approve(Map<String, String> body) {
		return browser.postJson("/api/approvals/" + id + "/approve", JsonMapper.shared().writeValueAsString(body));
	}

	private JsonNode lastMessage() {
		JsonNode messages = json(browser.get("/api/conversations/latest").body()).path("messages");
		return messages.get(messages.size() - 1);
	}

	@Test
	void theCardIsStillThereAfterLoadingThePageAgain() {
		JsonNode message = lastMessage();

		assertThat(message.path("status").asString()).isEqualTo("WAITING_APPROVAL");
		assertThat(message.at("/card/id").asString()).isEqualTo(id);
		assertThat(message.at("/card/text").asString()).isEqualTo("I can join.");
		assertThat(message.at("/card/answers").asString()).contains("Lan", "Alpha");
	}

	@Test
	void anotherTaskLeavesTheCardOpen() {
		model.answer(REPLY.replace("EMAIL_REPLY", "NOT_SUPPORTED").replace("email-reply", "none").replace("WORKFLOW", "DENY"));
		browser.postJson("/api/runs",
				"{\"request\":\"Delete the email from Lan\",\"conversationId\":\"" + conversation + "\"}");

		JsonNode card = json(approve(Map.of("text", "I can join.")).body());

		assertThat(card.path("state").asString()).isEqualTo("SENT");
		assertThat(google.sent).hasSize(1);
	}

	@Test
	void sendsTheTextThatWasOnTheScreen() {
		JsonNode card = json(approve(Map.of("text", "I can join at 22:15.")).body());

		assertThat(card.path("state").asString()).isEqualTo("SENT");
		assertThat(card.path("text").asString()).isEqualTo("I can join at 22:15.");
		assertThat(card.path("answers").asString()).contains("Alpha");
		assertThat(approve(Map.of("text", "Something else")).body()).contains("I can join at 22:15.");
		assertThat(google.sent).hasSize(1);
		assertThat(lastMessage().path("status").asString()).isEqualTo("COMPLETED");
	}

	@Test
	void refusesContentThatCannotBeSent() {
		for (String text : List.of(" ", "x".repeat(2001), "a\0b")) {
			assertThat(approve(Map.of("text", text)).body()).isEqualTo("{\"code\":\"INVALID_TEXT\"}");
		}
		assertThat(approve(Map.of("text", "Yes", "subject", "Other")).body()).isEqualTo("{\"code\":\"INVALID_SUBJECT\"}");
		assertThat(browser.postJson("/api/approvals/" + id + "/approve", "not json").statusCode()).isEqualTo(400);

		assertThat(google.sendRequests).hasValue(0);
		assertThat(lastMessage().at("/card/state").asString()).isEqualTo("WAITING");
	}

	@Test
	void sendsANewEmailWithTheSubjectOnTheScreen() {
		model.answer(REPLY.replace("EMAIL_REPLY", "NEW_EMAIL").replace("email-reply", "new-email"),
				"{\"action\":\"WRITE\",\"person\":\"none\",\"subject\":\"Late\",\"text\":\"I am late.\"}");
		id = json(browser.postJson("/api/runs", "{\"request\":\"Write to minh@example.com that I am late\"}").body()).at("/card/id")
			.asString();

		for (String subject : List.of("", " ", "x".repeat(201), "a\r\nBcc: eve@example.com")) {
			assertThat(approve(Map.of("text", "I am late.", "subject", subject)).body()).isEqualTo("{\"code\":\"INVALID_SUBJECT\"}");
		}
		assertThat(approve(Map.of("text", "I am late.")).body()).isEqualTo("{\"code\":\"INVALID_SUBJECT\"}");
		assertThat(google.sendRequests).hasValue(0);

		JsonNode card = json(approve(Map.of("text", "I am late.", "subject", "Very late")).body());
		assertThat(card.path("state").asString()).isEqualTo("SENT");
		assertThat(card.path("kind").asString()).isEqualTo("NEW_EMAIL");
		assertThat(card.path("subject").asString()).isEqualTo("Very late");
		assertThat(google.sent.values().iterator().next()).contains("To: minh@example.com\r\n", "Subject: Very late\r\n");
	}

	private static final LocalDate TOMORROW = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);

	private void anEventWaits() {
		anEventWaits("NEW");
	}

	private void anEventWaits(String change) {
		google.addMessage("m2", "Lan <lan@example.com>", "Kite", Instant.now().minusSeconds(3600), "Kite wombat tomorrow at 10:00");
		model.meetings = JsonMapper.shared()
			.writeValueAsString(Map.of("meetings",
					List.of(Map.ofEntries(Map.entry("email", "E1"), Map.entry("title", "Kite wombat"), Map.entry("date", TOMORROW.toString()),
							Map.entry("date_words", "tomorrow"), Map.entry("weekday", "none"), Map.entry("start", "10:00"),
							Map.entry("end", "none"), Map.entry("time_words", "10:00"), Map.entry("other_zone", false),
							Map.entry("location", "none"), Map.entry("change", change), Map.entry("old_date", "none"),
							Map.entry("old_start", "none")))));
		model.answer(REPLY.replace("EMAIL_REPLY", "EMAIL_EVENT").replace("email-reply", "email-event"), SEARCH.replace("Alpha", "Kite"));
		id = json(browser.postJson("/api/runs", "{\"request\":\"Add Kite to my calendar\"}").body()).at("/card/id").asString();
	}

	private static Map<String, Object> event(int position, String title, String start, String end) {
		return Map.of("position", position, "title", title, "start", TOMORROW + "T" + start, "end", TOMORROW + "T" + end, "location", "");
	}

	@SafeVarargs
	private JsonNode events(String button, Map<String, Object>... events) {
		return json(browser.postJson("/api/approvals/" + id + "/" + button,
				JsonMapper.shared().writeValueAsString(Map.of("events", List.of(events)))).body());
	}

	@Test
	void createsTheEventAsItWasOnTheScreen(CapturedOutput output) {
		anEventWaits();
		google.events.add(Map.of("id", "e1", "status", "confirmed", "summary", "Design review", "start",
				Map.of("dateTime", TOMORROW + "T11:30:00+07:00"), "end", Map.of("dateTime", TOMORROW + "T12:30:00+07:00")));

		JsonNode check = events("check", event(1, "Alpha wombat", "11:00", "12:00")).path("events").get(0);
		assertThat(check.path("checked").asBoolean()).isTrue();
		assertThat(check.path("problem").isNull()).isTrue();
		assertThat(check.at("/overlaps/0/title").asString()).isEqualTo("Design review");
		assertThat(google.createRequests).isEmpty();

		JsonNode card = events("approve", event(1, "Alpha walk", "11:00", "12:00"));
		assertThat(card.path("state").asString()).isEqualTo("SENT");
		assertThat(card.at("/events/0/state").asString()).isEqualTo("DONE");
		assertThat(card.at("/events/0/title").asString()).isEqualTo("Alpha walk");
		assertThat(google.created).singleElement().satisfies(event -> assertThat(event.path("summary").asString()).isEqualTo("Alpha walk"));
		assertThat(events("approve", event(1, "Other", "11:00", "12:00")).at("/events/0/title").asString()).isEqualTo("Alpha walk");
		assertThat(google.createRequests).hasSize(1);
		assertThat(lastMessage().path("status").asString()).isEqualTo("COMPLETED");
		assertThat(output.getAll()).doesNotContain("wombat", "Alpha walk", "Design review");
	}

	@Test
	void movesTheEventToTheTimeOnTheScreen(CapturedOutput output) {
		OffsetDateTime old = OffsetDateTime.parse(TOMORROW + "T09:00:00+07:00");
		google.addEvent("e1", "Kite wombat", old, old.plusMinutes(30), Map.of());
		anEventWaits("MOVED");

		JsonNode shown = lastMessage().at("/card/events/0");
		assertThat(shown.path("kind").asString()).isEqualTo("MOVE");
		assertThat(shown.path("oldStart").asString()).startsWith(TOMORROW + "T09:00");
		assertThat(events("approve", event(1, "Another title", "10:00", "10:30")).at("/problems/0/code").asString()).isEqualTo("NOT_EDITABLE");
		assertThat(google.moveRequests).isEmpty();

		JsonNode card = events("approve", event(1, "Kite wombat", "10:15", "10:45"));
		assertThat(card.at("/events/0/state").asString()).isEqualTo("DONE");
		assertThat(google.moved).singleElement()
			.satisfies(change -> assertThat(change.at("/start/dateTime").asString()).startsWith(TOMORROW + "T10:15"));
		events("approve", event(1, "Kite wombat", "11:00", "11:30"));
		assertThat(google.moveRequests).hasSize(1);
		assertThat(google.createRequests).as("no second event").isEmpty();
		assertThat(output.getAll()).doesNotContain("wombat");
	}

	@Test
	void refusesEventsThatCannotBeCreated() {
		anEventWaits();

		assertThat(events("approve").toString()).isEqualTo("{\"code\":\"INVALID_EVENTS\",\"problems\":[{\"position\":null,\"code\":\"NOTHING_TICKED\"}]}");
		assertThat(events("approve", event(1, "Alpha", "11:00", "10:00")).at("/problems/0/code").asString()).isEqualTo("END_BEFORE_START");
		assertThat(events("approve", event(2, "Alpha", "10:00", "11:00")).at("/problems/0/code").asString()).isEqualTo("UNKNOWN_POSITION");
		assertThat(events("check", event(1, " ", "10:00", "11:00")).at("/events/0/problem").asString()).isEqualTo("TITLE");
		assertThat(approve(Map.of("text", "I can join.")).body()).isEqualTo("{\"code\":\"INVALID_REQUEST\"}");
		assertThat(browser.postJson("/api/approvals/" + id + "/approve", "{\"events\":[null]}").statusCode()).isEqualTo(400);

		assertThat(google.createRequests).isEmpty();
		assertThat(lastMessage().at("/card/state").asString()).isEqualTo("WAITING");
	}

	@Test
	void anEmailCardTakesNoEvents() {
		assertThat(events("approve", event(1, "Alpha", "10:00", "11:00")).toString()).isEqualTo("{\"code\":\"INVALID_REQUEST\"}");
		assertThat(events("check", event(1, "Alpha", "10:00", "11:00")).toString()).isEqualTo("{\"code\":\"APPROVAL_NOT_FOUND\"}");
	}

	@Test
	void theEventsOfSomebodyElseCannotBeCheckedOrCreated() {
		anEventWaits();
		jdbc.update("INSERT INTO app_user (id, google_subject, email, created_at) VALUES (gen_random_uuid(), 'other', 'ben@example.com', now())");
		jdbc.update("UPDATE approval SET user_id = (SELECT id FROM app_user WHERE google_subject = 'other')");

		for (String button : List.of("approve", "check")) {
			assertThat(browser.send("POST", "/api/approvals/" + id + "/" + button, null, "{\"events\":[]}").statusCode()).isEqualTo(403);
			assertThat(events(button, event(1, "Alpha", "10:00", "11:00")).path("code").asString()).isEqualTo("APPROVAL_NOT_FOUND");
		}
		assertThat(google.createRequests).isEmpty();
	}

	@Test
	void denyingSendsNothing() {
		JsonNode card = json(browser.postJson("/api/approvals/" + id + "/deny", "").body());
		assertThat(card.path("state").asString()).isEqualTo("DENIED");

		assertThat(json(approve(Map.of("text", "I can join.")).body()).path("state").asString()).isEqualTo("DENIED");
		assertThat(google.sendRequests).hasValue(0);
	}

	@Test
	void anExpiredCardSendsNothing() {
		jdbc.update("UPDATE approval SET created_at = now() - interval '1 hour', expires_at = now() - interval '1 minute'");

		assertThat(json(approve(Map.of("text", "I can join.")).body()).path("state").asString()).isEqualTo("EXPIRED");
		assertThat(google.sendRequests).hasValue(0);
	}

	@ParameterizedTest
	@ValueSource(strings = { "approve", "deny" })
	void onlyTheOwnerWithATokenCanDecide(String button) {
		String path = "/api/approvals/" + id + "/" + button;
		assertThat(browser.send("POST", path, null, "{\"text\":\"Yes\"}").statusCode()).isEqualTo(403);
		assertThat(browser.postJson("/api/approvals/unknown/" + button, "{\"text\":\"Yes\"}").statusCode()).isEqualTo(404);

		// Only one Google account can be connected at a time, so the card is given to somebody else
		jdbc.update("INSERT INTO app_user (id, google_subject, email, created_at) VALUES (gen_random_uuid(), 'other', 'ben@example.com', now())");
		jdbc.update("UPDATE approval SET user_id = (SELECT id FROM app_user WHERE google_subject = 'other')");
		var response = browser.postJson(path, "{\"text\":\"Yes\"}");

		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.body()).isEqualTo("{\"code\":\"APPROVAL_NOT_FOUND\"}");
		assertThat(google.sendRequests).hasValue(0);
		assertThat(jdbc.queryForObject("SELECT state FROM approval", String.class)).isEqualTo("WAITING");
	}

	@Test
	void saysWhetherSendingAndCreatingAreAllowed() {
		assertThat(browser.connection().path("sending").asString()).isEqualTo("GRANTED");
		assertThat(browser.connection().path("creating").asString()).isEqualTo("GRANTED");

		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.GMAIL), "refresh-1");
		assertThat(browser.connection().path("sending").asString()).isEqualTo("MISSING");
		assertThat(browser.connection().path("creating").asString()).isEqualTo("MISSING");
	}

	@Test
	void disconnectingCancelsTheCardAndDeletesTheContent() {
		browser.sendWithCsrf("DELETE", "/api/connection");
		browser.signIn(FakeGoogle.ANNA);

		assertThat(jdbc.queryForObject("SELECT state FROM approval", String.class)).isEqualTo("CANCELLED");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM outgoing_email", Integer.class)).isZero();
		assertThat(lastMessage().at("/card/text").isNull()).isTrue();
	}

}
