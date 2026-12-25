package com.claudeduet.connectors.calendar;

import java.time.Duration;
import java.time.Instant;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class CalendarRangeTests {

	private static final Instant NOW = Instant.parse("2026-12-24T08:00:00Z");

	private static final Instant LATER = Instant.parse("2027-01-04T08:00:00Z");

	private static final Duration WEEK = Duration.ofDays(7);

	@Test
	void completesTheRangeToSevenDays() {
		assertThat(CalendarRange.of(null, null, NOW)).isEqualTo(new CalendarRange(NOW, NOW.plus(WEEK)));
		assertThat(CalendarRange.of(LATER, null, NOW)).isEqualTo(new CalendarRange(LATER, LATER.plus(WEEK)));
		assertThat(CalendarRange.of(null, LATER, NOW)).isEqualTo(new CalendarRange(LATER.minus(WEEK), LATER));
		assertThat(CalendarRange.of(NOW, LATER, NOW)).isEqualTo(new CalendarRange(NOW, LATER));
	}

	@Test
	void refusesAWrongRange() {
		for (Instant[] wrong : new Instant[][] { { LATER, NOW }, { NOW, NOW }, { Instant.MIN, null }, { null, Instant.MAX },
				{ Instant.MAX, null } }) {
			assertThat(catchThrowableOfType(ConnectorException.class, () -> CalendarRange.of(wrong[0], wrong[1], NOW))
				.getCode()).isEqualTo(Code.INVALID_ARGUMENTS);
		}
	}

}
