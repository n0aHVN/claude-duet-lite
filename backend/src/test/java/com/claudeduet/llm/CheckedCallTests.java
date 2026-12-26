package com.claudeduet.llm;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelCallListener.Status;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.support.TestClock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import tools.jackson.databind.JsonNode;

import static com.claudeduet.llm.Outputs.EMAIL;
import static com.claudeduet.llm.Outputs.MEETING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Retries and limits of a checked call, with the email prompt as the example. */
class CheckedCallTests {

	private static final Duration ATTEMPT = Duration.ofSeconds(65);

	private final TestClock clock = new TestClock();

	private final RunBudget budget = new RunBudget(3, 4, Duration.ofMillis(1), Duration.ofSeconds(140), clock);

	private final Deque<Supplier<Reply>> replies = new ArrayDeque<>();

	private final List<ModelCall> calls = new ArrayList<>();

	private int requests;

	private Outcome<EmailAnalysis> analyze() {
		return new EmailAnalyzer(new ModelClient() {

			@Override
			public Reply complete(List<Message> messages, String schemaName, JsonNode schema) {
				requests++;
				return replies.remove().get();
			}

			@Override
			public Duration longestAttempt() {
				return ATTEMPT;
			}
		}).analyze(EMAIL, calls::add, budget);
	}

	private CheckedCallTests answers(String content) {
		replies.add(() -> new Reply(content, "test/model", 10, 5, null));
		return this;
	}

	private CheckedCallTests fails(Reason reason) {
		return fails(reason, null, Duration.ZERO);
	}

	private CheckedCallTests fails(Reason reason, Duration retryAfter, Duration duration) {
		replies.add(() -> {
			clock.forward(duration);
			throw new ModelException(reason, "failure " + requests, null, retryAfter);
		});
		return this;
	}

	private ModelException failure() {
		return catchThrowableOfType(ModelException.class, this::analyze);
	}

	@Test
	void triesAgainAfterTemporaryFailures() {
		fails(Reason.RATE_LIMITED).fails(Reason.UNAVAILABLE).answers(MEETING);

		Outcome<EmailAnalysis> outcome = analyze();

		assertThat(outcome.valid()).isTrue();
		assertThat(outcome.attempts()).as("a failed try is no answer").hasSize(1);
		assertThat(calls).extracting(ModelCall::number).containsExactly(1, 2, 3);
		assertThat(calls).extracting(ModelCall::status).containsExactly(Status.FAILED, Status.FAILED, Status.VALID);
		assertThat(calls).extracting(ModelCall::errorCode).containsExactly("RATE_LIMITED", "UNAVAILABLE", null);
	}

	@Test
	void givesUpAfterThreeExtraTriesAndReportsTheLastFailure() {
		fails(Reason.UNAVAILABLE).fails(Reason.UNAVAILABLE).fails(Reason.UNAVAILABLE).fails(Reason.RATE_LIMITED);

		ModelException failure = failure();

		assertThat(failure.getReason()).isEqualTo(Reason.RATE_LIMITED);
		assertThat(failure).hasMessage("failure 4");
		assertThat(requests).isEqualTo(4);
		assertThat(calls).hasSize(4);
	}

	@ParameterizedTest
	@EnumSource(mode = Mode.EXCLUDE, names = { "RATE_LIMITED", "UNAVAILABLE" })
	void triesOnceWhenWaitingCannotHelp(Reason reason) {
		fails(reason);

		assertThat(failure().getReason()).isEqualTo(reason);
		assertThat(requests).isEqualTo(1);
	}

	@Test
	void anInvalidAnswerStillGetsOneCorrectionWithTriesOfItsOwn() {
		fails(Reason.UNAVAILABLE).answers("not JSON").fails(Reason.UNAVAILABLE).answers(MEETING);

		Outcome<EmailAnalysis> outcome = analyze();

		assertThat(outcome.valid()).isTrue();
		assertThat(outcome.attempts()).hasSize(2);
		assertThat(calls).extracting(ModelCall::number).containsExactly(1, 2, 3, 4);
	}

	@Test
	void aSecondInvalidAnswerIsNotCorrectedAgain() {
		answers("not JSON").answers("not JSON").answers(MEETING);

		assertThat(analyze().valid()).isFalse();
		assertThat(requests).isEqualTo(2);
	}

	@Test
	void theWholeRunHasFourExtraTries() {
		fails(Reason.UNAVAILABLE).fails(Reason.UNAVAILABLE).fails(Reason.UNAVAILABLE).answers(MEETING);
		analyze();
		requests = 0;
		fails(Reason.UNAVAILABLE).fails(Reason.UNAVAILABLE).answers(MEETING);

		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);
		assertThat(requests).isEqualTo(2);
	}

	@Test
	void startsNoTryThatCannotEndInTime() {
		fails(Reason.UNAVAILABLE, null, ATTEMPT).fails(Reason.UNAVAILABLE, null, ATTEMPT).answers(MEETING);

		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);
		assertThat(requests).isEqualTo(2);
	}

	@Test
	void doesNotWaitWhenTheProviderAsksForTooLong() {
		fails(Reason.RATE_LIMITED, Duration.ofMinutes(10), Duration.ZERO).answers(MEETING);
		long start = System.nanoTime();

		assertThat(failure().getReason()).isEqualTo(Reason.RATE_LIMITED);
		assertThat(requests).isEqualTo(1);
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(5));
	}

	@Test
	void leavesTheCorrectionOutWhenThereIsNoTime() {
		replies.add(() -> {
			clock.forward(Duration.ofSeconds(76));
			return new Reply("not JSON", "test/model", 10, 5, null);
		});
		answers(MEETING);

		assertThat(analyze().valid()).isFalse();
		assertThat(requests).isEqualTo(1);
	}

	@Test
	void doesNotStartWithoutTime() {
		clock.forward(Duration.ofSeconds(76));
		answers(MEETING);

		assertThat(failure().getReason()).isEqualTo(Reason.OUT_OF_TIME);
		assertThat(requests).isZero();
	}

	@Test
	void stopsWhenTheThreadIsInterrupted() {
		fails(Reason.UNAVAILABLE).answers(MEETING);
		Thread.currentThread().interrupt();

		assertThat(failure().getReason()).isEqualTo(Reason.UNAVAILABLE);
		assertThat(Thread.interrupted()).as("still marked as interrupted").isTrue();
		assertThat(requests).isEqualTo(1);
	}

}
