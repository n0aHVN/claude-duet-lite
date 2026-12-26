package com.claudeduet.llm;

import java.time.Duration;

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

	@Test
	void theDefaultsAreTheDocumentedOnes() {
		RunBudget defaults = RunBudgets.defaults();

		assertThat(defaults.hasTimeFor(Duration.ofSeconds(139))).isTrue();
		assertThat(defaults.hasTimeFor(Duration.ofSeconds(141))).isFalse();
		assertThat(defaults.takeRetry(3, null, ATTEMPT)).isEmpty();
	}

}
