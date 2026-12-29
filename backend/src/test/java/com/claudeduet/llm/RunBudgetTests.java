package com.claudeduet.llm;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget.Limits;
import com.claudeduet.support.TestClock;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RunBudgetTests {

	private static final Duration ATTEMPT = Duration.ofSeconds(65);

	private final TestClock clock = new TestClock();

	private final RunBudget budget = new RunBudget(3, 4, Duration.ofSeconds(1), Duration.ofSeconds(140), clock);

	@Test
	void oneCallGetsThreeExtraTries() {
		assertThat(budget.takeRetry(0, null, ATTEMPT)).isPresent();
		assertThat(budget.takeRetry(1, null, ATTEMPT)).isPresent();
		assertThat(budget.takeRetry(2, null, ATTEMPT)).isPresent();
		assertThat(budget.takeRetry(3, null, ATTEMPT)).isEmpty();
	}

	@Test
	void allCallsOfARunShareFourExtraTries() {
		for (int i = 0; i < 3; i++) {
			assertThat(budget.takeRetry(i, null, ATTEMPT)).isPresent();
		}

		assertThat(budget.takeRetry(0, null, ATTEMPT)).isPresent();
		assertThat(budget.takeRetry(1, null, ATTEMPT)).isEmpty();
	}

	@Test
	void waitsAtLeastAsLongAsTheProviderAsks() {
		assertThat(budget.takeRetry(0, Duration.ofSeconds(20), ATTEMPT)).contains(Duration.ofSeconds(20));
		assertThat(budget.takeRetry(1, Duration.ZERO, ATTEMPT)).get()
			.satisfies(wait -> assertThat(wait).isGreaterThanOrEqualTo(Duration.ofSeconds(2)));
	}

	@Test
	void allowsATryOnlyWhenTheWaitAndTheLongestAttemptFit() {
		assertThat(budget.takeRetry(0, Duration.ofSeconds(75), ATTEMPT)).isPresent();
		assertThat(budget.takeRetry(0, Duration.ofSeconds(76), ATTEMPT)).isEmpty();
	}

	@Test
	void aRefusedTryCostsNothing() {
		for (int i = 0; i < 10; i++) {
			assertThat(budget.takeRetry(0, Duration.ofHours(1), ATTEMPT)).isEmpty();
		}

		assertThat(budget.takeRetry(0, null, ATTEMPT)).isPresent();
	}

	@Test
	void afterOneFullTimeoutThereIsTimeForOneMoreAttempt() {
		clock.forward(ATTEMPT);
		assertThat(budget.takeRetry(0, null, ATTEMPT)).isPresent();

		clock.forward(ATTEMPT.plusSeconds(1));
		assertThat(budget.takeRetry(1, null, ATTEMPT)).isEmpty();
	}

	@Test
	void knowsWhetherSomethingCanStillEndInTime() {
		clock.forward(Duration.ofSeconds(75));
		assertThat(budget.hasTimeFor(ATTEMPT)).isTrue();

		clock.forward(Duration.ofSeconds(1));
		assertThat(budget.hasTimeFor(ATTEMPT)).isFalse();
	}

	private static Reply reply(int tokens, String cost) {
		return new Reply("", "test/model", tokens, 0, (cost != null) ? new BigDecimal(cost) : null);
	}

	private RunBudget limited(int steps, int tokens, String cost) {
		return new RunBudget(3, 4, Duration.ofSeconds(1), Duration.ofSeconds(140), new Limits(steps, tokens, new BigDecimal(cost), 2),
				clock);
	}

	@Test
	void countsTheStepsOfAnAgentOnly() {
		RunBudget two = limited(2, 1000, "1");
		assertThat(two.takeStep()).isEqualTo(1);

		assertThat(two.blocks(1, 0, true)).isEmpty();
		assertThat(two.blocks(2, 0, true)).contains(Reason.STEP_LIMIT);
		assertThat(two.blocks(2, 0, false)).isEmpty();
	}

	@Test
	void countsTheTokensOfEveryCall() {
		RunBudget small = limited(20, 1000, "1");
		small.charge(reply(600, null));

		assertThat(small.blocks(1, 400, false)).isEmpty();
		assertThat(small.blocks(1, 401, false)).contains(Reason.TOKEN_LIMIT);
	}

	@Test
	void expectsTheNextCallToCostAsMuchAsTheMostExpensiveOne() {
		RunBudget cheap = limited(20, 1000, "0.02");
		cheap.charge(reply(1, "0.008"));
		assertThat(cheap.blocks(1, 1, false)).isEmpty();
		assertThat(cheap.blocks(2, 1, false)).contains(Reason.COST_LIMIT);

		cheap.charge(reply(1, "0.005"));
		assertThat(cheap.blocks(1, 1, false)).contains(Reason.COST_LIMIT);
		assertThat(cheap.used().costUsd()).isEqualByComparingTo("0.013");
	}

	@Test
	void neverRunsMoreBranchesAtOnceThanAllowed() {
		AtomicInteger running = new AtomicInteger();
		AtomicInteger most = new AtomicInteger();
		List<CompletableFuture<Void>> work = IntStream.range(0, 5).mapToObj(i -> CompletableFuture.runAsync(() -> budget.inBranch(() -> {
			most.accumulateAndGet(running.incrementAndGet(), Math::max);
			pause();
			return running.decrementAndGet();
		}), Thread::startVirtualThread)).toList();
		work.forEach(CompletableFuture::join);

		assertThat(most).hasValue(2);
	}

	private static final Limits SMALL = new Limits(2, 1000, new BigDecimal("0.01"), 2);

	@Test
	void aShareThatIsUsedUpLeavesTheOtherOneAlone() {
		RunBudget whole = limited(20, 10_000, "1");
		RunBudget email = whole.share(SMALL, Duration.ofSeconds(60), "email");
		RunBudget calendar = whole.share(SMALL, Duration.ofSeconds(60), "calendar");

		email.charge(reply(900, "0.004"));
		email.takeStep();

		assertThat(email.blocks(1, 101, false)).contains(Reason.TOKEN_LIMIT);
		assertThat(calendar.blocks(1, 1000, false)).isEmpty();
		assertThat(calendar.used().tokens()).isZero();
		assertThat(whole.used().tokens()).isEqualTo(900);
		assertThat(whole.used().steps()).isEqualTo(1);
		assertThat(whole.used().costUsd()).isEqualByComparingTo("0.004");
	}

	@Test
	void aShareCannotUseMoreThanTheWholeRunHasLeft() {
		RunBudget whole = limited(20, 1000, "1");
		RunBudget share = whole.share(SMALL, Duration.ofSeconds(60), "email");
		whole.charge(reply(600, null));

		assertThat(share.blocks(1, 400, false)).isEmpty();
		assertThat(share.blocks(1, 401, false)).contains(Reason.TOKEN_LIMIT);
	}

	@Test
	void aClosedShareAllowsNothingAndIsClosedOnlyOnce() {
		RunBudget whole = limited(20, 1000, "1");
		RunBudget share = whole.share(SMALL, Duration.ofSeconds(60), "email");

		assertThat(share.close()).isTrue();
		assertThat(share.close()).isFalse();

		assertThat(share.blocks(1, 1, false)).contains(Reason.OUT_OF_TIME);
		assertThat(share.hasTimeFor(Duration.ZERO)).isFalse();
		assertThat(share.takeRetry(0, null, Duration.ZERO)).isEmpty();
		assertThat(whole.blocks(1, 1, false)).isEmpty();
	}

	@Test
	void aShareEndsBeforeTheRun() {
		clock.forward(Duration.ofSeconds(10));
		RunBudget share = budget.share(SMALL, Duration.ofSeconds(60), "email");
		assertThat(share.startedAfter()).isEqualTo(Duration.ofSeconds(10));

		clock.forward(Duration.ofSeconds(59));
		assertThat(share.hasTimeFor(ATTEMPT)).as("it only has to start in time").isTrue();
		assertThat(share.elapsed()).isEqualTo(Duration.ofSeconds(59));

		clock.forward(Duration.ofSeconds(1));
		assertThat(share.hasTimeFor(ATTEMPT)).isFalse();
		assertThat(budget.hasTimeFor(ATTEMPT)).isTrue();
	}

	@Test
	void aReviewMayUseMoreTokensButNotMoreMoney() {
		RunBudgets budgets = new RunBudgets(3, 4, Duration.ofSeconds(1), Duration.ofSeconds(140), 20, 50_000,
				new BigDecimal("0.02"), 2, 100_000);
		RunBudget run = budgets.start();
		assertThat(run.blocks(1, 50_001, false)).contains(Reason.TOKEN_LIMIT);
		run.charge(reply(1000, "0.011"));

		budgets.allowReview(run);

		assertThat(run.blocks(1, 99_000, false)).contains(Reason.COST_LIMIT);
		assertThat(run.blocks(0, 99_000, false)).isEmpty();
		assertThat(run.blocks(0, 99_001, false)).contains(Reason.TOKEN_LIMIT);
	}

	private static void pause() {
		try {
			Thread.sleep(50);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	@Test
	void theDefaultsAreTheDocumentedOnes() {
		RunBudget defaults = RunBudgets.defaults();

		assertThat(defaults.hasTimeFor(Duration.ofSeconds(139))).isTrue();
		assertThat(defaults.hasTimeFor(Duration.ofSeconds(141))).isFalse();
		assertThat(defaults.takeRetry(3, null, ATTEMPT)).isEmpty();
		assertThat(Limits.DEFAULT).isEqualTo(new Limits(20, 50_000, new BigDecimal("0.02"), 2));
	}

}
