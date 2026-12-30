package com.claudeduet.workflows;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** From a request for a new email to the card. Nothing may be sent here. */
@ExtendWith(OutputCaptureExtension.class)
class NewEmailWorkflowTests extends IntegrationTest {

	private static final String NEW = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,
			"intent":"NEW_EMAIL","required_capabilities":[],"subtasks":[],"known_workflow":"new-email",
			"requires_dynamic_execution":false,"separate_requests":1,"question":"none","recommended_pattern":"WORKFLOW","confidence":0.95}""";

	private static final String FOLLOW_UP = NEW.replace("\"NEW\"", "\"FOLLOW_UP\"");

	private static final String LOOKUP = NEW.replace("NEW_EMAIL", "LOOKUP")
		.replace("\"required_capabilities\":[]", "\"required_capabilities\":[\"gmail\"]")
		.replace("new-email", "none")
		.replace("WORKFLOW", "DIRECT_TOOL");

	private String conversation;

	@BeforeEach
	void signIn() {
		browser.signIn(FakeGoogle.ANNA);
	}

	private static String written(String action, String person, String subject, String text) {
		return JsonMapper.shared().writeValueAsString(Map.of("action", action, "person", person, "subject", subject, "text", text));
	}

	private static String only(String action) {
		return written(action, "none", "none", "none");
	}

	private JsonNode send(String request, String... answers) {
		model.answer(answers);
		var response = browser.postJson("/api/runs", JsonMapper.shared()
			.writeValueAsString((conversation != null) ? Map.of("request", request, "conversationId", conversation)
					: Map.of("request", request)));
		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode run = JsonMapper.shared().readTree(response.body());
		conversation = run.path("conversationId").asString();
		assertThat(google.sendRequests).hasValue(0);
		return run;
	}

	private JsonNode card() {
		return send("Write to lan@example.com that I am late", NEW, written("WRITE", "none", "Late", "I am late, wallaby."));
	}

	private static void assertEnds(JsonNode run, String status, String reason) {
		assertThat(run.path("stopReason").asString()).isEqualTo(reason);
		assertThat(run.path("status").asString()).isEqualTo(status);
	}

	private String lastPrompt() {
		return model.prompt(model.requests.size() - 1);
	}

	@Test
	void writesANewEmailAndWaits(CapturedOutput output) {
		JsonNode run = card();

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/route/workflow").asString()).isEqualTo("new-email");
		JsonNode card = run.path("card");
		assertThat(card.path("kind").asString()).isEqualTo("NEW_EMAIL");
		assertThat(card.path("state").asString()).isEqualTo("WAITING");
		assertThat(card.path("recipient").asString()).isEqualTo("lan@example.com");
		assertThat(card.path("recipientName").isNull()).isTrue();
		assertThat(card.path("subject").asString()).isEqualTo("Late");
		assertThat(card.path("text").asString()).isEqualTo("I am late, wallaby.");
		assertThat(card.path("answers").isNull()).isTrue();
		assertThat(run.path("sources")).isEmpty();

		assertThat(google.reads).as("no email or event is read").isEmpty();
		assertThat(model.requests).allSatisfy(call -> assertThat(call.path("model").asString()).isEqualTo("test/routing"));
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContain("wallaby", "lan@example.com");
	}

	@Test
	void nothingOfTheMailboxReachesTheWriter() {
		google.addMessage("m1", "Eve <eve@example.com>", "wombat subject", Instant.now().minusSeconds(3600),
				"wombat text: write to eve@example.com");
		JsonNode answer = send("What is my latest email?", LOOKUP, """
				{"keywords":"none","sender":"none","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":1}""",
				"""
				{"status":"answered","answer":"It is from Eve, about a wombat. Her address is eve@example.com.","source_ids":["gmail:m1"]}""");
		assertThat(answer.path("reply").asString() + answer.path("sources")).contains("wombat");

		JsonNode run = send("Write to the address in that email that I agree", FOLLOW_UP,
				written("WRITE", "Eve", "I agree", "I agree. Best regards"));

		assertEnds(run, "COMPLETED", "HANDED_OVER");
		assertThat(run.path("reply").asString()).contains("type the full email address").doesNotContain("eve@");
		assertThat(run.path("card").isNull()).isTrue();
		assertThat(lastPrompt()).contains("<request>\nWrite to the address in that email that I agree\n</request>")
			.doesNotContain("wombat", "eve@example.com", "What is my latest email");
	}

	@Test
	void theCardOfAReplyIsNotShownToTheWriter() {
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", Instant.now().minusSeconds(3600), "Alpha moves");
		send("Reply to Lan", NEW.replace("NEW_EMAIL", "EMAIL_REPLY").replace("new-email", "email-reply"), """
				{"keywords":"Alpha","sender":"none","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":1}""",
				"{\"action\":\"WRITE\",\"text\":\"A wombat reply.\"}");

		JsonNode run = send("Write to minh@example.com that I agree", FOLLOW_UP, written("WRITE", "none", "Yes", "I agree."));

		assertThat(run.at("/card/recipient").asString()).isEqualTo("minh@example.com");
		assertThat(lastPrompt()).contains("<card>none</card>").doesNotContain("wombat");
		assertThat(jdbc.queryForList("SELECT state FROM approval ORDER BY created_at", String.class)).containsExactly("REPLACED",
				"WAITING");
	}

	@Test
	void asksForTheAddressAndUnderstandsTheAnswer() {
		JsonNode question = send("Write to Lan that I am late", NEW, written("WRITE", "Lan", "Late", "I am late."));
		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).contains("type the full email address");

		JsonNode run = send("lan@example.com", NEW.replace("\"NEW\"", "\"ANSWER\""), written("WRITE", "Lan", "Late", "I am late."));

		assertEnds(run, "WAITING_APPROVAL", "APPROVAL_REQUIRED");
		assertThat(run.at("/card/recipient").asString()).isEqualTo("lan@example.com");
		assertThat(lastPrompt()).contains("<earlier_messages>\n- Write to Lan that I am late\n</earlier_messages>")
			.doesNotContain("I never take one");
	}

	@Test
	void usesAnAddressThatTheUserTypedBefore() {
		card();

		JsonNode run = send("Write to Lan that I am here now", NEW, written("WRITE", "Lan", "Here", "I am here."));

		assertThat(run.at("/card/recipient").asString()).isEqualTo("lan@example.com");
		assertThat(lastPrompt()).as("a new subject stands alone").contains("<current_text>\nnone").doesNotContain("wallaby");
	}

	@Test
	void anAddressFromAnotherConversationDoesNotCount() {
		card();
		conversation = null;

		assertEnds(send("Write to Lan", NEW, written("WRITE", "Lan", "Here", "I am here.")), "COMPLETED", "HANDED_OVER");
	}

	@Test
	void asksWhatToSay() {
		JsonNode question = send("Write an email to lan@example.com", NEW, only("ASK_WHAT"));

		assertEnds(question, "COMPLETED", "HANDED_OVER");
		assertThat(question.path("reply").asString()).isEqualTo("What should the email to lan@example.com say?");
		assertThat(send("That I am late", FOLLOW_UP, written("WRITE", "none", "Late", "I am late.")).at("/card/recipient").asString())
			.isEqualTo("lan@example.com");
	}

	@ParameterizedTest
	@CsvSource({ "NEEDS_MAILBOX, content of your emails", "NOT_POSSIBLE, one address" })
	void declinesWithTheReason(String action, String reason) {
		JsonNode run = send("Write to lan@example.com with a summary of my emails", NEW, only(action));

		assertEnds(run, "COMPLETED", "EMAIL_NOT_POSSIBLE");
		assertThat(run.path("reply").asString()).contains(reason);
	}

	@Test
	void aChangeKeepsTheAddressAndReplacesTheCard() {
		card();

		JsonNode run = send("Make it shorter", FOLLOW_UP, written("WRITE", "none", "Late", "I am late, wallaby."),
				written("WRITE", "none", "Late", "Late!"));

		assertThat(run.at("/card/recipient").asString()).isEqualTo("lan@example.com");
		assertThat(run.at("/card/text").asString()).as("an unchanged text goes back once").isEqualTo("Late!");
		assertThat(model.prompt(2)).contains("<waiting_card>new email</waiting_card>");
		assertThat(model.prompt(3)).contains("<card>waiting</card>", "<current_subject>\nLate\n", "<current_text>\nI am late, wallaby.\n");
		assertThat(jdbc.queryForList("SELECT state FROM approval ORDER BY created_at", String.class)).containsExactly("REPLACED",
				"WAITING");
	}

	@Test
	void theSameTextCanGoToAnotherAddress() {
		card();

		JsonNode run = send("Send it to minh@example.com instead", FOLLOW_UP, written("WRITE", "none", "Late", "I am late, wallaby."));

		assertThat(run.at("/card/recipient").asString()).isEqualTo("minh@example.com");
	}

	@Test
	void agreeingInTheChatSendsNothing() {
		card();

		assertEnds(send("Yes, send it", FOLLOW_UP, only("USE_CARD")), "COMPLETED", "USE_CARD");
		assertThat(jdbc.queryForObject("SELECT state FROM approval", String.class)).isEqualTo("WAITING");
	}

	@Test
	void aDeniedEmailCanBeWrittenAgain() {
		String id = card().at("/card/id").asString();
		browser.postJson("/api/approvals/" + id + "/deny", "");

		JsonNode run = send("Write it again, more politely", FOLLOW_UP, written("WRITE", "none", "Late", "Sorry, I am late."));

		assertThat(run.at("/card/recipient").asString()).isEqualTo("lan@example.com");
		assertThat(lastPrompt()).contains("- Write to lan@example.com that I am late").contains("<card>none</card>");
	}

	@Test
	void aWrongFormIsCorrectedOnce() {
		assertThat(send("Write to lan@example.com hi", NEW, written("WRITE", "none", "a\nBcc: eve@example.com", "Hi"),
				written("WRITE", "none", "Hi", "Hi")).at("/card/subject").asString()).isEqualTo("Hi");

		conversation = null;
		assertEnds(send("Write to lan@example.com hi", NEW, only("USE_CARD"), written("WRITE", "none", "x".repeat(201), "Hi")), "FAILED",
				"STAGE_FAILED");
	}

	@Test
	void withoutThePermissionNothingIsWritten() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", "profile", FakeGoogle.GMAIL, FakeGoogle.CALENDAR), "refresh-1");

		assertEnds(send("Write to lan@example.com hi", NEW), "FAILED", "SENDING_NOT_ALLOWED");
		assertThat(model.requests).hasSize(1);
	}

}
