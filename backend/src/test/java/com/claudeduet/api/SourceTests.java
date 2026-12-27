package com.claudeduet.api;

import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeGoogle.Failure;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** Each row of specs/004-daily-brief-skills/contracts/open-source.md. */
class SourceTests extends IntegrationTest {

	private static final String AGENT = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,"intent":"LOOKUP",
			"required_capabilities":["gmail"],"subtasks":[],"known_workflow":"none","requires_dynamic_execution":true,
			"separate_requests":1,"question":"none","recommended_pattern":"SINGLE_AGENT","confidence":0.95}""";

	@BeforeEach
	void signIn() {
		browser.signIn(FakeGoogle.ANNA);
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", List.of("INBOX"), FakeGoogle.part("text/plain",
				"Hello team. ".repeat(40) + "The review is\nmoved to 15:00 because the room was taken. Kind regards"));
		google.events.add(Map.of("id", "e1", "summary", "Alpha review", "start", Map.of("dateTime", "2026-12-25T15:00:00+07:00"),
				"end", Map.of("dateTime", "2026-12-25T16:00:00+07:00")));
	}

	/** Reads the event and the email and gives the ID of the run. The event is source 1, the email is source 2. */
	private String answered(boolean opened) {
		model.answer(AGENT);
		model.askFor("calendar_list_events {\"from\":\"2026-12-25T00:00:00+07:00\",\"to\":\"2026-12-26T00:00:00+07:00\"}",
				"gmail_search_messages {\"keywords\":\"Alpha\"}");
		if (opened) {
			model.askFor("gmail_get_message {\"message_id\":\"S2\"}");
		}
		model.answer("DONE", """
				{"quotes":[{"source_label":"S2","quote":"The review is moved to 15:00"}],"status":"answered",
				"answer":"It is at 15:00 now.","source_labels":["S1","S2"],"question":"none"}""");
		JsonNode run = json(browser.postJson("/api/runs", "{\"request\":\"Why was the review moved?\"}").body());
		assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(run.path("sources").valueStream().map(source -> source.path("type").asString())).containsExactly("CALENDAR",
				"GMAIL");
		return run.path("id").asString();
	}

	private static JsonNode json(String body) {
		return JsonMapper.shared().readTree(body);
	}

	private JsonNode open(String run, int position) {
		var response = browser.get("/api/runs/" + run + "/evidence/" + position);
		assertThat(response.statusCode()).isEqualTo(200);
		return json(response.body());
	}

	@Test
	void showsExactlyThePassageAndSavesOnlyItsPlace() {
		String run = answered(true);
		google.reads.clear();

		JsonNode source = open(run, 2);

		assertThat(source.path("text").valueStream().map(JsonNode::asString)).containsExactly("The review is moved to 15:00");
		assertThat(source.path("textState").asString()).isEqualTo("SHOWN");
		assertThat(source.path("sender").asString()).isEqualTo("Lan <lan@example.com>");
		assertThat(source.path("gmailUrl").asString()).isEqualTo("https://mail.google.com/mail/#all/m1");
		assertThat(google.reads).hasSize(1);
		assertThat(jdbc.queryForMap("SELECT position, length FROM evidence_passage")).containsEntry("position", 2)
			.containsEntry("length", "The review is moved to 15:00".length());
		assertThat(jdbc.queryForList("SELECT evidence::text FROM evidence", String.class).toString()).doesNotContain("15:00 because");
	}

	@Test
	void showsThePreviewWhenOnlyThatWasUsed() {
		JsonNode source = open(answered(false), 2);

		assertThat(source.path("text").valueStream().map(JsonNode::asString)).containsExactly("Preview of m1");
		assertThat(count("evidence_passage")).isZero();
	}

	@Test
	void anEventHasDetailsButNoText() {
		String run = answered(true);
		google.reads.clear();

		JsonNode source = open(run, 1);

		assertThat(source.path("title").asString()).isEqualTo("Alpha review");
		assertThat(source.path("startsAt").asString()).isEqualTo("2026-12-25T08:00:00Z");
		assertThat(source.path("textState").asString()).isEqualTo("NONE");
		assertThat(source.path("text")).isEmpty();
		assertThat(source.path("gmailUrl").isNull()).isTrue();
		assertThat(google.reads).isEmpty();
	}

	@Test
	void saysWhenTheEmailIsGoneOrCannotBeRead() {
		String run = answered(true);
		google.readFailures.add(new Failure(403, "insufficientPermissions", null));
		JsonNode unavailable = open(run, 2);
		assertThat(unavailable.path("textState").asString()).isEqualTo("UNAVAILABLE");
		assertThat(unavailable.path("text")).isEmpty();

		google.messages.remove("m1");
		JsonNode gone = open(run, 2);
		assertThat(gone.path("textState").asString()).isEqualTo("GONE");
		assertThat(gone.path("text")).isEmpty();
		assertThat(gone.path("gmailUrl").isNull()).isTrue();
		assertThat(count("email")).isZero();
	}

	@Test
	void anUnknownSourceAndOneOfAnotherUserGetTheSameAnswer() {
		String run = answered(true);
		String unknown = "/api/runs/00000000-0000-0000-0000-000000000000/evidence/1";
		google.reads.clear();

		// Only one Google account can be connected at a time, so the run is given to somebody else
		for (String path : List.of("/api/runs/" + run + "/evidence/9", unknown, "/api/runs/no-id/evidence/1")) {
			assertRefused(path);
		}
		jdbc.update("INSERT INTO app_user (id, google_subject, email, created_at) SELECT gen_random_uuid(), 'other', 'ben@example.com', now()");
		jdbc.update("UPDATE run SET user_id = (SELECT id FROM app_user WHERE email = 'ben@example.com')");
		assertRefused("/api/runs/" + run + "/evidence/2");
		assertThat(google.reads).isEmpty();
		assertThat(new TestBrowser(port, google).get("/api/runs/" + run + "/evidence/2").statusCode()).isEqualTo(401);
	}

	private void assertRefused(String path) {
		var response = browser.get(path);
		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.body()).isEqualTo("{\"code\":\"SOURCE_NOT_FOUND\"}");
	}

}
