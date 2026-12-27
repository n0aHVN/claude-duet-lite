package com.claudeduet.api;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.claudeduet.llm.ModelClient;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/** A run whose process stopped continues when the user asks for it. */
class ResumeTests extends IntegrationTest {

	private static final String QUESTION = "What is my account name in the email from the shop?";

	private static final String ROUTE = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,"intent":"LOOKUP",
			"required_capabilities":["gmail"],"subtasks":[],"known_workflow":"none","requires_dynamic_execution":true,
			"separate_requests":1,"question":"none","recommended_pattern":"SINGLE_AGENT","confidence":0.95}""";

	/** Calls of the model for {@link #QUESTION}: route, Skill, plan, three steps, answer. */
	private static final int CALLS = 7;

	@MockitoSpyBean
	private ModelClient client;

	private final AtomicInteger calls = new AtomicInteger();

	/** The call at which the process stops, or 0. */
	private volatile int stopAt;

	private volatile Runnable duringCall;

	@BeforeEach
	void prepare() {
		calls.set(0);
		stopAt = 0;
		duringCall = null;
		doAnswer(call -> {
			if (calls.get() + 1 == stopAt) {
				// Like the end of the process: no code of the app ends the run
				throw new Stopped();
			}
			calls.incrementAndGet();
			if (duringCall != null) {
				duringCall.run();
			}
			return call.callRealMethod();
		}).when(client).complete(any(ModelClient.Request.class));
		browser.signIn(FakeGoogle.ANNA);
		google.addMessage("m1", "Shop <shop@example.com>", "Welcome", List.of("INBOX"),
				FakeGoogle.part("text/plain", "Thank you. ".repeat(80) + "Your account name is quokka_92."));
	}

	private static final class Stopped extends Error {
	}

	private static String answer(String status, String text, String... labels) {
		List<Map<String, String>> quotes = List.of(labels)
			.stream()
			.map(label -> Map.of("source_label", label, "quote", "Your account name is quokka_92."))
			.toList();
		return JsonMapper.shared()
			.writeValueAsString(Map.of("quotes", quotes, "status", status, "answer", text, "source_labels", labels, "question", "none"));
	}

	private void stopAt(int call) {
		model.answer(ROUTE);
		model.askFor("gmail_search_messages {\"sender\":\"shop\"}");
		model.askFor("gmail_get_message {\"message_id\":\"S1\"}");
		model.answer("DONE", answer("answered", "Your account name is quokka_92.", "S1"));
		stopAt = call;
		var response = browser.postJson("/api/runs", JsonMapper.shared().writeValueAsString(Map.of("request", QUESTION)));
		assertThat(response.statusCode()).isEqualTo(500);
		stopAt = 0;
		assertThat(jdbc.queryForObject("SELECT status FROM run", String.class)).isNull();
		assertThat(latest().at("/messages/0/canContinue").asBoolean()).isTrue();
	}

	private String runId() {
		return jdbc.queryForObject("SELECT id::text FROM run", String.class);
	}

	private static Path progress(String runId) {
		return Path.of("target/progress", runId + ".json");
	}

	private JsonNode resume() {
		var response = browser.sendWithCsrf("POST", "/api/runs/" + runId() + "/resume");
		assertThat(response.statusCode()).isEqualTo(200);
		return JsonMapper.shared().readTree(response.body());
	}

	private JsonNode latest() {
		return JsonMapper.shared().readTree(browser.get("/api/conversations/latest").body());
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 2, 3, 4, 5, 6, 7 })
	void goesOnAfterTheLastFinishedStep(int call) {
		stopAt(call);
		assertThat(jdbc.queryForList("SELECT result::text FROM run_step WHERE kind = 'READ'", String.class).toString())
			.doesNotContain("quokka", "shop", "Welcome");

		JsonNode run = resume();

		assertThat(run.path("status").asString()).isEqualTo("COMPLETED");
		assertThat(run.path("reply").asString()).isEqualTo("Your account name is quokka_92.");
		assertThat(run.at("/sources/0/line").asString()).startsWith("Email from Shop");
		assertThat(calls).as("no finished call is made again").hasValue(CALLS);
		assertThat(jdbc.queryForObject("SELECT tokens FROM run", Integer.class)).isEqualTo(CALLS * 120);
		assertThat(count("run_step")).isZero();
		assertThat(progress(runId())).doesNotExist();
		assertThat(latest().path("messages")).hasSize(1);
		assertThat(latest().at("/messages/0/canContinue").asBoolean(true)).isFalse();
	}

	@Test
	void anEndedRunGivesItsAnswerAgain() {
		stopAt(CALLS);
		JsonNode run = resume();

		assertThat(resume()).isEqualTo(run);
		assertThat(calls).hasValue(CALLS);
	}

	@Test
	void onlyOneRequestContinuesARun() {
		stopAt(CALLS);
		AtomicInteger second = new AtomicInteger();
		duringCall = () -> second.set(browser.sendWithCsrf("POST", "/api/runs/" + runId() + "/resume").statusCode());

		assertThat(resume().path("status").asString()).isEqualTo("COMPLETED");
		assertThat(second).hasValue(409);
		assertThat(calls).hasValue(CALLS);
	}

	@Test
	void nobodyContinuesTheRunOfSomeoneElse() {
		jdbc.update("INSERT INTO app_user (id, google_subject, email, created_at) VALUES (gen_random_uuid(), 'ben', 'ben@example.com', now())");
		jdbc.update("INSERT INTO run (id, user_id, request, started_at) SELECT gen_random_uuid(), id, 'Hi', now() FROM app_user"
				+ " WHERE email = 'ben@example.com'");

		var response = browser.sendWithCsrf("POST", "/api/runs/" + runId() + "/resume");

		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.body()).contains("RUN_NOT_FOUND");
		assertThat(calls).hasValue(0);
	}

	@Test
	void anOldRunIsNotContinued() {
		stopAt(5);
		assertThat(progress(runId())).exists();
		jdbc.update("UPDATE run_step SET created_at = now() - interval '24 hours'");
		assertThat(latest().at("/messages/0/canContinue").asBoolean(true)).isFalse();

		JsonNode run = resume();

		assertThat(run.path("status").asString()).isEqualTo("FAILED");
		assertThat(run.path("stopReason").asString()).isEqualTo("INTERRUPTED");
		assertThat(calls).hasValue(4);
		assertThat(count("run_step")).isZero();
	}

	@Test
	void anUpdatedPromptEndsTheRun() {
		stopAt(5);
		jdbc.update("UPDATE run_step SET prompt_hash = 'other' WHERE kind = 'MODEL'");

		JsonNode run = resume();

		assertThat(run.path("status").asString()).isEqualTo("FAILED");
		assertThat(run.path("stopReason").asString()).isEqualTo("CANNOT_CONTINUE");
		assertThat(calls).hasValue(4);
	}

	@Test
	void anEmailThatIsGoneIsNotAnsweredFrom() {
		stopAt(CALLS);
		google.messages.clear();
		model.reset();
		model.answer("DONE", answer("not_found", "none"));

		JsonNode run = resume();

		assertThat(run.path("reply").asString()).doesNotContain("quokka");
		assertThat(run.path("sources")).isEmpty();
		// Route, Skill, plan and the first step are used again; the two later answers were paid but no longer fit
		assertThat(calls).hasValue(CALLS - 1 + 2);
		assertThat(jdbc.queryForObject("SELECT tokens FROM run", Integer.class)).isEqualTo((CALLS - 1 + 2) * 120);
	}

}
