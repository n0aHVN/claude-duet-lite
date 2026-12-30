package com.claudeduet.approval;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/** The only place that says which values an event may have (FR-033). It is asked before a card appears and after Approve. */
public final class EventRules {

	public static final int MAX_TITLE = 200;

	public static final int MAX_LOCATION = 200;

	private static final Duration LONGEST = Duration.ofHours(24);

	/** {@code NOTHING_TICKED} belongs to no single event. {@code NOT_EDITABLE}: another title or place for an event that is only moved. */
	public enum Problem {

		NOTHING_TICKED, UNKNOWN_POSITION, TITLE, LOCATION, TIME_NOT_REAL, IN_THE_PAST, TOO_FAR, END_BEFORE_START, TOO_LONG, NOT_EDITABLE

	}

	private EventRules() {
	}

	/** The first problem. {@code start} and {@code end} are null when they could not be read. */
	public static Optional<Problem> check(String title, LocalDateTime start, LocalDateTime end, String location, ZoneId zone,
			Instant now) {
		if (title == null || title.isBlank() || !isLine(title, MAX_TITLE)) {
			return Optional.of(Problem.TITLE);
		}
		if (location != null && !isLine(location, MAX_LOCATION)) {
			return Optional.of(Problem.LOCATION);
		}
		return checkTimes(start, end, zone, now);
	}

	public static Optional<Problem> checkTimes(LocalDateTime start, LocalDateTime end, ZoneId zone, Instant now) {
		if (!isReal(start, zone) || !isReal(end, zone)) {
			return Optional.of(Problem.TIME_NOT_REAL);
		}
		if (!start.atZone(zone).toInstant().isAfter(now)) {
			return Optional.of(Problem.IN_THE_PAST);
		}
		if (start.isAfter(LocalDateTime.ofInstant(now, zone).plusYears(1))) {
			return Optional.of(Problem.TOO_FAR);
		}
		if (!end.isAfter(start)) {
			return Optional.of(Problem.END_BEFORE_START);
		}
		return (Duration.between(start, end).compareTo(LONGEST) > 0) ? Optional.of(Problem.TOO_LONG) : Optional.empty();
	}

	/** Null when it is not a date and time, such as 2027-02-30T10:00. */
	public static LocalDateTime time(String text) {
		try {
			return (text != null) ? LocalDateTime.parse(text).truncatedTo(ChronoUnit.MINUTES) : null;
		}
		catch (DateTimeException ex) {
			return null;
		}
	}

	/** Null when it is not a date. */
	public static LocalDate date(String text) {
		try {
			return (text != null) ? LocalDate.parse(text) : null;
		}
		catch (DateTimeException ex) {
			return null;
		}
	}

	/** Null when it is not a time of day. */
	public static LocalTime timeOfDay(String text) {
		try {
			return (text != null) ? LocalTime.parse(text) : null;
		}
		catch (DateTimeException ex) {
			return null;
		}
	}

	/** {@code named} is the weekday that the email names, or null. */
	public static boolean fits(LocalDate date, DayOfWeek named) {
		return named == null || date.getDayOfWeek() == named;
	}

	/** In some zones the clock jumps, so a time can be missing on one day. */
	private static boolean isReal(LocalDateTime time, ZoneId zone) {
		return time != null && !zone.getRules().getValidOffsets(time).isEmpty();
	}

	private static boolean isLine(String text, int longest) {
		return text.length() <= longest
				&& text.chars().noneMatch(sign -> Character.isISOControl(sign) || sign == '\u2028' || sign == '\u2029');
	}

}
