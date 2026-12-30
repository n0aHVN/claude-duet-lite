package com.claudeduet.approval;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import com.claudeduet.approval.EventRules.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class EventRulesTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final Instant NOW = Instant.parse("2026-12-30T03:00:00Z");

	private static Problem check(String title, String start, String end, String location, ZoneId zone) {
		return EventRules.check(title, EventRules.time(start), EventRules.time(end), location, zone, NOW).orElse(null);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "-", value = { "2026-12-31T10:00, 2026-12-31T11:00, -", "2026-12-30T10:01, 2026-12-31T10:01, -",
			"2027-12-30T10:00, 2027-12-30T11:00, -", "2026-12-30T10:00, 2026-12-30T11:00, IN_THE_PAST",
			"2027-12-30T10:01, 2027-12-30T11:00, TOO_FAR", "2026-12-31T10:00, 2026-12-31T10:00, END_BEFORE_START",
			"2026-12-31T10:00, 2026-12-31T09:00, END_BEFORE_START", "2026-12-31T10:00, 2027-01-01T10:01, TOO_LONG",
			"2027-02-30T10:00, 2027-03-01T10:00, TIME_NOT_REAL", "2026-12-31T10:00, 2026-12-31T25:00, TIME_NOT_REAL",
			"tomorrow, 2026-12-31T11:00, TIME_NOT_REAL", "2026-12-31T10:00, -, TIME_NOT_REAL" })
	void checksTheTimes(String start, String end, Problem problem) {
		assertThat(check("Alpha", start, end, "", ZONE)).isEqualTo(problem);
	}

	@Test
	void aTimeThatTheClockLeavesOutIsNotReal() {
		// In Berlin the clock goes from 02:00 to 03:00 on this day
		assertThat(check("Alpha", "2027-03-28T02:30", "2027-03-28T04:00", "", ZoneId.of("Europe/Berlin")))
			.isEqualTo(Problem.TIME_NOT_REAL);
		assertThat(check("Alpha", "2027-03-28T02:30", "2027-03-28T04:00", "", ZONE)).isNull();
	}

	@Test
	void checksTitleAndPlace() {
		String start = "2026-12-31T10:00";
		String end = "2026-12-31T11:00";
		assertThat(check("Họp Beta", start, end, null, ZONE)).isNull();
		assertThat(check("a".repeat(200), start, end, "b".repeat(200), ZONE)).isNull();
		for (String title : new String[] { null, " ", "a\nb", "a".repeat(201) }) {
			assertThat(check(title, start, end, "", ZONE)).isEqualTo(Problem.TITLE);
		}
		for (String place : new String[] { "a\nb", "a".repeat(201) }) {
			assertThat(check("Alpha", start, end, place, ZONE)).isEqualTo(Problem.LOCATION);
		}
	}

	@Test
	void theWeekdayHasToFit() {
		LocalDate thursday = LocalDate.of(2026, 12, 31);
		assertThat(EventRules.fits(thursday, DayOfWeek.THURSDAY)).isTrue();
		assertThat(EventRules.fits(thursday, DayOfWeek.FRIDAY)).isFalse();
		assertThat(EventRules.fits(thursday, null)).isTrue();
	}

	@Test
	void anEditedEndIsNoDefaultAnyMore() {
		EventValues values = new EventValues("Alpha", LocalDateTime.parse("2026-12-31T10:00"), LocalDateTime.parse("2026-12-31T11:00"),
				ZONE.getId(), null, "From an email.", true, List.of());

		assertThat(EventValues.ofJson(values.toJson())).isEqualTo(values);
		assertThat(values.edited("Alpha 2", values.start(), values.end(), "Room 3").endIsDefault()).isTrue();
		assertThat(values.edited("Alpha", values.start(), values.end().minusMinutes(30), "").endIsDefault()).isFalse();
		assertThat(values.toString()).doesNotContain("Alpha");
	}

}
