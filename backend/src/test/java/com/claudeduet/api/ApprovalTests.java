package com.claudeduet.api;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** The buttons of a card, from the request of the browser to the email. */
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
	void saysWhetherSendingIsAllowed() {
		assertThat(browser.connection().path("sending").asString()).isEqualTo("GRANTED");

		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.GMAIL), "refresh-1");
		assertThat(browser.connection().path("sending").asString()).isEqualTo("MISSING");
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
