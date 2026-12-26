package com.claudeduet.common;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class BackoffTests {

	private final Backoff backoff = new Backoff(Duration.ofSeconds(1));

	@RepeatedTest(20)
	void doublesTheWaitAndAddsAtMostHalf() {
		assertThat(backoff.delay(0)).isBetween(Duration.ofSeconds(1), Duration.ofMillis(1500));
		assertThat(backoff.delay(1)).isBetween(Duration.ofSeconds(2), Duration.ofSeconds(3));
		assertThat(backoff.delay(2)).isBetween(Duration.ofSeconds(4), Duration.ofSeconds(6));
	}

	@Test
	void readsSecondsAndDates() {
		String inAMinute = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC).plusMinutes(1));
		String aMinuteAgo = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC).minusMinutes(1));

		assertThat(Backoff.retryAfter("7")).isEqualTo(Duration.ofSeconds(7));
		assertThat(Backoff.retryAfter(inAMinute)).isBetween(Duration.ofSeconds(55), Duration.ofSeconds(60));
		assertThat(Backoff.retryAfter(aMinuteAgo)).isZero();
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "soon", "-3", "99999999999" })
	void ignoresWhatItCannotRead(String value) {
		assertThat(Backoff.retryAfter(value)).isNull();
	}

}
