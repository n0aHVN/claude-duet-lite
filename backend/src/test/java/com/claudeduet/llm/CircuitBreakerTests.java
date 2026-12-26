package com.claudeduet.llm;

import java.time.Duration;

import com.claudeduet.support.TestClock;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CircuitBreakerTests {

	private final TestClock clock = new TestClock();

	private final CircuitBreaker breaker = new CircuitBreaker(5, Duration.ofSeconds(30), clock);

	private void fail(int times) {
		for (int i = 0; i < times; i++) {
			assertThat(breaker.allowsCall()).isTrue();
			breaker.failed();
		}
	}

	@Test
	void pausesAfterFiveFailuresInARow() {
		fail(4);
		assertThat(breaker.allowsCall()).isTrue();

		breaker.failed();

		assertThat(breaker.allowsCall()).isFalse();
		clock.forward(Duration.ofSeconds(29));
		assertThat(breaker.allowsCall()).isFalse();
	}

	@Test
	void anAnswerEndsTheSeries() {
		fail(4);
		breaker.worked();
		fail(4);

		assertThat(breaker.allowsCall()).isTrue();
	}

	@Test
	void letsExactlyOneTrialCallThrough() {
		fail(5);
		clock.forward(Duration.ofSeconds(30));

		assertThat(breaker.allowsCall()).isTrue();
		assertThat(breaker.allowsCall()).isFalse();
	}

	@Test
	void aTrialThatWorksEndsThePause() {
		fail(5);
		clock.forward(Duration.ofSeconds(30));
		assertThat(breaker.allowsCall()).isTrue();

		breaker.worked();

		fail(4);
		assertThat(breaker.allowsCall()).isTrue();
	}

	@Test
	void aTrialThatFailsStartsThePauseAgain() {
		fail(5);
		clock.forward(Duration.ofSeconds(30));
		fail(1);

		assertThat(breaker.allowsCall()).isFalse();
		clock.forward(Duration.ofSeconds(29));
		assertThat(breaker.allowsCall()).isFalse();
		clock.forward(Duration.ofSeconds(1));
		assertThat(breaker.allowsCall()).isTrue();
	}

	@Test
	void zeroSwitchesThePauseOff() {
		CircuitBreaker off = new CircuitBreaker(0, Duration.ofSeconds(30), clock);
		for (int i = 0; i < 20; i++) {
			off.failed();
		}

		assertThat(off.allowsCall()).isTrue();
	}

}
