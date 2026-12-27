package com.claudeduet.observability;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import com.claudeduet.llm.Email;
import com.claudeduet.llm.EmailAnalyzer;
import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelCallListener.Status;
import com.claudeduet.llm.ModelClient.StopReason;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

class ModelCallRecorderTests extends IntegrationTest {

	private static final Email EMAIL = new Email("lan@example.com", "Secret subject", "Secret body",
			ZonedDateTime.parse("2026-12-24T08:30:00+07:00[Asia/Ho_Chi_Minh]"));

	private static final String VALID = """
			{"evidence_quote":"Secret body","status":"ok","reason":"Secret reason","priority":"low","summary":"s",
			"action":"none","meeting":{"announced":false,"title":"unknown","date":"unknown","start_time":"unknown",
			"end_time":"unknown","time_zone":"unknown"}}""";

	private static final String WRONG_QUOTE = VALID.replace("Secret body", "Secret invention");

	@Autowired
	private ModelCallRecorder recorder;

	@Autowired
	private RunBudgets budgets;

	@Autowired
	private AppUserRepository users;

	@Autowired
	private RunRepository runs;

	@Autowired
	private SpanRepository spans;

	private UUID runId;

	@BeforeEach
	void createRun() {
		runId = newRun();
	}

	private UUID newRun() {
		AppUser user = users.findByGoogleSubject("a").orElseGet(() -> users.save(new AppUser("a", "anna@example.com")));
		return runs.save(new Run(user.getId(), "Secret request")).getId();
	}

	@SafeVarargs
	private void analyze(Supplier<Reply>... replies) {
		Deque<Supplier<Reply>> queue = new ArrayDeque<>(List.of(replies));
		new EmailAnalyzer((messages, name, schema) -> queue.remove().get()).analyze(EMAIL, recorder.forRun(runId),
				budgets.start());
	}

	private static Supplier<Reply> reply(String content, String cost) {
		return () -> new Reply(content, "test/model-2026", 100, 20, (cost != null) ? new BigDecimal(cost) : null);
	}

	private static Supplier<Reply> failure(Reason reason, Reply reply) {
		return () -> {
			throw new ModelException(reason, "No answer", reply);
		};
	}

	private Run run() {
		return runs.findById(runId).orElseThrow();
	}

	@Test
	void recordsPromptModelTokensAndCostOfACall() {
		analyze(reply(VALID, "0.0004"));

		Span span = spans.findByRunIdOrderByCreatedAt(runId).getFirst();
		assertThat(jdbc.queryForObject("SELECT type FROM span", String.class)).isEqualTo("MODEL_CALL");
		assertThat(span.getName()).isEqualTo("email-analysis");
		assertThat(span.getOutcome()).isEqualTo("VALID");
		assertThat(span.getErrorCode()).isNull();
		assertThat(span.getDurationMs()).isNotNegative();
		assertThat(span.getSanitizedArgs())
			.containsOnlyKeys("prompt_version", "prompt_sha256", "model", "try", "input_tokens", "output_tokens",
					"stop_reason", "cost_usd")
			.containsEntry("prompt_version", "v1")
			.containsEntry("try", 1)
			.containsEntry("model", "test/model-2026")
			.containsEntry("input_tokens", 100)
			.containsEntry("output_tokens", 20)
			.containsEntry("stop_reason", "STOP");
		assertThat((String) span.getSanitizedArgs().get("prompt_sha256")).hasSize(64);
		assertThat(run().getTokens()).isEqualTo(120);
		assertThat(run().getCost()).isEqualByComparingTo("0.0004");
	}

	@Test
	void recordsTheStepOfAnAgentAndWhyTheModelStopped() {
		PromptTemplate prompt = PromptTemplate.load("agent-step", "v1");
		Reply reads = new Reply("Secret text", "test/model-2026", 100, 20, null, StopReason.TOOL_CALLS,
				List.of(new ToolCall("call_1", "gmail_search_messages", "{\"sender\":\"Secret name\"}")));

		recorder.forRun(runId).onCall(new ModelCall(prompt, "test/model", reads, Status.VALID, null, 5, 1, 3));

		Span span = spans.findByRunIdOrderByCreatedAt(runId).getFirst();
		assertThat(span.getSanitizedArgs()).containsEntry("step", 3).containsEntry("stop_reason", "TOOL_CALLS");
		assertThat(span.getSanitizedArgs().toString()).doesNotContain("Secret");
	}

	@Test
	void recordsAnInvalidAnswerAndItsCorrectionSeparately() {
		analyze(reply(WRONG_QUOTE, "0.0004"), reply(VALID, "0.0005"));

		assertThat(spans.findByRunIdOrderByCreatedAt(runId)).extracting(Span::getOutcome, Span::getErrorCode)
			.containsExactly(tuple("INVALID", "RULES"),
					tuple("VALID", null));
		assertThat(run().getTokens()).isEqualTo(240);
		assertThat(run().getCost()).isEqualByComparingTo("0.0009");
	}

	@Test
	void recordsAFailedCallWithItsReason() {
		assertThatExceptionOfType(ModelException.class)
			.isThrownBy(() -> analyze(failure(Reason.REJECTED, null)));

		Span span = spans.findByRunIdOrderByCreatedAt(runId).getFirst();
		assertThat(span.getOutcome()).isEqualTo("FAILED");
		assertThat(span.getErrorCode()).isEqualTo("REJECTED");
		assertThat(span.getSanitizedArgs()).containsOnlyKeys("prompt_version", "prompt_sha256", "model", "try");
		assertThat(run().getTokens()).isZero();
		assertThat(run().getCost()).isNull();
	}

	@Test
	void recordsEveryTryWithItsNumber() {
		analyze(failure(Reason.RATE_LIMITED, null), reply(WRONG_QUOTE, null), failure(Reason.UNAVAILABLE, null),
				reply(VALID, null));

		assertThat(spans.findByRunIdOrderByCreatedAt(runId))
			.extracting(Span::getOutcome, Span::getErrorCode, span -> span.getSanitizedArgs().get("try"))
			.containsExactly(tuple("FAILED", "RATE_LIMITED", 1), tuple("INVALID", "RULES", 2),
					tuple("FAILED", "UNAVAILABLE", 3), tuple("VALID", null, 4));
	}

	@Test
	void countsTheTokensOfAnAnswerThatWasCutOff() {
		assertThatExceptionOfType(ModelException.class).isThrownBy(() -> analyze(
				failure(Reason.CUT_OFF, new Reply("", "test/model-2026", 100, 4000, new BigDecimal("0.01")))));

		assertThat(run().getTokens()).isEqualTo(4100);
		assertThat(run().getCost()).isEqualByComparingTo("0.01");
	}

	@Test
	void leavesTheCostEmptyWhenAnyCallReportsNone() {
		analyze(reply(WRONG_QUOTE, null), reply(VALID, "0.0005"));

		assertThat(run().getTokens()).isEqualTo(240);
		assertThat(run().getCost()).isNull();
	}

	@Test
	void savingARunDoesNotOverwriteItsTotals() {
		Run before = run();
		analyze(reply(VALID, "0.0004"));

		runs.save(before);

		assertThat(run().getTokens()).isEqualTo(120);
		assertThat(run().getCost()).isEqualByComparingTo("0.0004");
	}

	@Test
	void addsUpCallsThatRunAtTheSameTime() {
		IntStream.range(0, 20).parallel().forEach(i -> analyze(reply(VALID, "0.0001")));

		assertThat(run().getTokens()).isEqualTo(2400);
		assertThat(run().getCost()).isEqualByComparingTo("0.002");
	}

	@Test
	void keepsEachRunApart() {
		analyze(reply(VALID, "0.0004"));
		runId = newRun();
		analyze(reply(VALID, "0.0004"));

		assertThat(run().getTokens()).isEqualTo(120);
		assertThat(spans.findByRunIdOrderByCreatedAt(runId)).hasSize(1);
	}

	@Test
	void storesNoText() {
		analyze(reply(WRONG_QUOTE, null), reply(VALID, null));

		assertThat(jdbc.queryForList("SELECT span::text FROM span", String.class)).hasSize(2)
			.noneMatch(row -> row.toLowerCase().contains("secret"));
	}

}
