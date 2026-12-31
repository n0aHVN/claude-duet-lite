package com.claudeduet.api;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import com.claudeduet.watch.EmailWatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** What an open page gets to know about messages of the app. */
class MessageTests extends IntegrationTest {

	@Autowired
	private EmailWatch watch;

	private UUID anna;

	private String runId;

	@BeforeEach
	void reportAnUrgentEmail() {
		browser.signIn(FakeGoogle.ANNA);
		anna = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		watch.check(anna, Instant.now().minus(Duration.ofHours(1)), true, false);
		google.addMessage("m1", "Lan Tran <lan@example.com>", "Plan", Instant.now().minus(Duration.ofMinutes(5)),
				"Please send the plan before 17:00.");
		model.answer("""
				{"emails":[{"label":"E1","quote":"before 17:00","reason":"Lan needs the plan today.","uncertain":false,
				"suspicious":false,"priority":"high"}]}""");
		watch.check(anna, Instant.now(), false, true);
		runId = jdbc.queryForObject("SELECT id::text FROM run", String.class);
	}

	private static JsonNode json(String body) {
		return JsonMapper.shared().readTree(body);
	}

	private JsonNode unread() {
		return json(browser.get("/api/messages").body());
	}

	private int read(TestBrowser from, String id) {
		return from.sendWithCsrf("POST", "/api/messages/" + id + "/read").statusCode();
	}

	@Test
	void showsAnAppMessageUntilItWasRead() {
		JsonNode entry = unread().get(0);
		JsonNode message = entry.path("message");
		assertThat(entry.path("conversationId").asString())
			.isEqualTo(jdbc.queryForObject("SELECT id::text FROM conversation", String.class));
		assertThat(message.path("runId").asString()).isEqualTo(runId);
		assertThat(message.path("request").isNull()).isTrue();
		assertThat(message.path("reply").asString()).startsWith("Urgent: 1 new email needs you.");
		assertThat(message.path("stopReason").asString()).isEqualTo("URGENT_EMAIL");
		assertThat(Instant.parse(message.path("sentAt").asString())).isAfter(Instant.now().minus(Duration.ofMinutes(1)));
		assertThat(message.path("unread").asBoolean()).isTrue();
		assertThat(message.path("sources")).hasSize(1);

		assertThat(read(browser, runId)).isEqualTo(204);
		assertThat(read(browser, runId)).isEqualTo(204);

		assertThat(unread()).isEmpty();
		JsonNode saved = json(browser.get("/api/conversations/latest").body()).path("messages").get(0);
		assertThat(saved.path("unread").asBoolean()).isFalse();
		assertThat(saved.path("runId").asString()).isEqualTo(runId);
	}

	@Test
	void itsSourceCanBeOpened() {
		var response = browser.get("/api/runs/" + runId + "/evidence/1");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json(response.body()).path("text").toString()).contains("before 17:00");
	}

	@Test
	void belongsToItsOwnerOnly() {
		// The app has one connection at a time, so the message is given to somebody else instead
		jdbc.update("INSERT INTO app_user (id, google_subject, email, created_at) VALUES (gen_random_uuid(), 'x', 'x@example.com', now())");
		jdbc.update("UPDATE run SET user_id = (SELECT id FROM app_user WHERE google_subject = 'x')");

		assertThat(unread()).isEmpty();
		assertThat(read(browser, runId)).isEqualTo(404);
		assertThat(jdbc.queryForObject("SELECT read_at IS NULL FROM run", Boolean.class)).isTrue();
		browser.cookie = null;
		assertThat(browser.get("/api/messages").statusCode()).isEqualTo(401);
	}

	@Test
	void onlyAnAppMessageCanBeReadAndNoneCanContinue() {
		jdbc.update("""
				INSERT INTO run (id, user_id, request, started_at) VALUES ('00000000-0000-0000-0000-000000000001', ?, 'Hi', now())""", anna);

		assertThat(read(browser, "00000000-0000-0000-0000-000000000001")).isEqualTo(404);
		assertThat(read(browser, UUID.randomUUID().toString())).isEqualTo(404);
		assertThat(browser.sendWithCsrf("POST", "/api/runs/" + runId + "/resume").statusCode()).isEqualTo(404);
	}

}
