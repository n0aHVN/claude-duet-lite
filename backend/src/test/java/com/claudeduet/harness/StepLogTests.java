package com.claudeduet.harness;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import com.claudeduet.llm.CannotContinueException;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.RunStepRepository;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** What is saved of a step and what a second execution gets back. Whole runs are in {@code ResumeTests}. */
class StepLogTests extends IntegrationTest {

	private static final PromptTemplate PROMPT = PromptTemplate.load("agent-step", "v1");

	private static final Map<String, Object> VALUES = Map.of("sender", "wombat");

	@Autowired
	private AppUserRepository users;

	@Autowired
	private RunRepository runs;

	@Autowired
	private RunStepRepository steps;

	private UUID run;

	@BeforeEach
	void openRun() {
		run = runs.save(new Run(users.save(new AppUser("a", "anna@example.com")).getId(), "Hi")).getId();
	}

	private StepLog log() {
		return new StepLog(run, steps);
	}

	private static Reply reply(String text) {
		return new Reply(text, "test/model", 100, 20, null);
	}

	private static ToolResult found(String... ids) {
		return new ToolResult(false, JsonMapper.shared()
			.valueToTree(Map.of("records", List.of(ids).stream().map(id -> Map.of("source_id", id, "text", "quokka " + id)).toList())));
	}

	private static List<String> ids(ToolResult result) {
		return result.content().path("records").valueStream().map(record -> record.path("source_id").asString()).toList();
	}

	@Test
	void givesFinishedAnswersInTheirOrder() {
		StepLog first = log();
		assertThat(first.next(PROMPT)).isEmpty();
		first.save(PROMPT, reply("one\0"));
		first.save(PROMPT, reply("two"));

		StepLog again = log();

		assertThat(again.size()).isEqualTo(2);
		assertThat(again.next(PROMPT)).contains(reply("one"));
		assertThat(again.next(PROMPT)).contains(reply("two"));
		assertThat(again.next(PROMPT)).isEmpty();
		again.save(PROMPT, reply("three"));
		assertThat(log().size()).isEqualTo(3);
	}

	@Test
	void refusesAnAnswerToAnotherPrompt() {
		log().save(PROMPT, reply("one"));
		jdbc.update("UPDATE run_step SET prompt_hash = 'other'");

		assertThatExceptionOfType(CannotContinueException.class).isThrownBy(() -> log().next(PROMPT));
	}

	@Test
	void aReadIsDoneAgainButGivesOnlyWhatItFoundBefore() {
		log().read("", "search", VALUES, () -> found("a", "b"));
		assertThat(jdbc.queryForList("SELECT * FROM run_step").toString()).doesNotContain("quokka", "wombat");

		assertThat(ids(log().read("", "search", VALUES, () -> found("new", "b", "a")))).containsExactly("a", "b");
	}

	@Test
	void whatNoLongerFitsIsDroppedAndStillCounts() {
		StepLog first = log();
		first.read("", "search", VALUES, () -> found("a", "b"));
		first.save(PROMPT, reply("about a"));

		StepLog again = log();
		assertThat(ids(again.read("", "search", VALUES, () -> found("b")))).containsExactly("b");

		assertThat(again.next(PROMPT)).isEmpty();
		assertThat(again.takeDiscarded()).containsExactly(reply("about a"));
		assertThat(again.takeDiscarded()).isEmpty();
		assertThat(log().size()).as("only the new read").isEqualTo(1);
	}

	@Test
	void workersCannotTakeEachOthersAnswers() {
		StepLog first = log();
		first.scope("calendar").save(PROMPT, reply("events"));
		first.scope("email").save(PROMPT, reply("emails"));
		first.save(PROMPT, reply("the run"));

		StepLog again = log();
		assertThat(again.next(PROMPT)).contains(reply("the run"));
		assertThat(again.scope("email").next(PROMPT)).contains(reply("emails"));
		assertThat(again.scope("email").next(PROMPT)).isEmpty();
		assertThat(again.scope("calendar").next(PROMPT)).contains(reply("events"));
	}

	@Test
	void aChangedReadOfOneWorkerKeepsTheStepsOfTheOther() {
		StepLog first = log();
		first.read("email", "search", VALUES, () -> found("a", "b"));
		first.scope("email").save(PROMPT, reply("emails"));
		first.scope("calendar").save(PROMPT, reply("events"));
		first.save(PROMPT, reply("compared"));

		StepLog again = log();
		again.read("email", "search", VALUES, () -> found("b"));

		assertThat(again.scope("email").next(PROMPT)).isEmpty();
		assertThat(again.scope("email").takeDiscarded()).containsExactly(reply("emails"));
		assertThat(again.next(PROMPT)).as("what follows the workers does not fit either").isEmpty();
		assertThat(again.takeDiscarded()).containsExactly(reply("compared"));
		assertThat(again.scope("calendar").next(PROMPT)).contains(reply("events"));
	}

	@Test
	void nothingIsSavedForAWorkerThatNobodyWaitsFor() {
		StepLog log = log();
		log.scope("email").close();

		log.scope("email").save(PROMPT, reply("late"));
		assertThat(ids(log.read("email", "search", VALUES, () -> found("a")))).containsExactly("a");
		log.scope("calendar").save(PROMPT, reply("in time"));

		assertThat(jdbc.queryForList("SELECT step_key FROM run_step", String.class)).containsExactly("calendar:agent-step-1");
	}

	@Test
	void aChangeIsNeverMadeTwice() {
		AtomicInteger made = new AtomicInteger();
		Supplier<Optional<String>> find = () -> (made.get() > 0) ? Optional.of("draft-1") : Optional.empty();
		Supplier<String> stopsAfterwards = () -> {
			made.incrementAndGet();
			throw new IllegalStateException("The app stops before it can note the result");
		};
		assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> log().change("draft", find, stopsAfterwards));

		assertThat(log().change("draft", find, stopsAfterwards)).isEqualTo("draft-1");
		assertThat(log().change("draft", Optional::empty, stopsAfterwards)).isEqualTo("draft-1");
		assertThat(made).hasValue(1);

		steps.deleteProgressOf(run);
		assertThat(log().change("draft", Optional::empty, stopsAfterwards)).as("also after the end of the run").isEqualTo("draft-1");
	}

}
