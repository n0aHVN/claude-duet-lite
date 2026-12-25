package com.claudeduet.connectors.calendar;

import java.time.Duration;
import java.time.Instant;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;

/** The time in which events are listed. An event that has started but not ended at {@code from} belongs to it. */
public record CalendarRange(Instant from, Instant to) {

	private static final Duration DEFAULT_RANGE = Duration.ofDays(7);

	/** Google cannot read years with more than four digits. */
	private static final Instant LATEST = Instant.parse("9999-01-01T00:00:00Z");

	public CalendarRange {
		if (!from.isBefore(to)) {
			throw invalid("from must be before to");
		}
	}

	/** Any end can be null. Without both it is the 7 days after {@code now}; a missing one is set to make 7 days. */
	public static CalendarRange of(Instant from, Instant to, Instant now) {
		check(from, "from");
		check(to, "to");
		Instant start = (from != null) ? from : (to != null) ? to.minus(DEFAULT_RANGE) : now;
		return new CalendarRange(start, (to != null) ? to : start.plus(DEFAULT_RANGE));
	}

	private static void check(Instant value, String name) {
		if (value != null && (value.isBefore(Instant.EPOCH) || value.isAfter(LATEST))) {
			throw invalid(name + " must be a date from 1970 to 9998");
		}
	}

	private static ConnectorException invalid(String message) {
		return new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.CALENDAR, message);
	}

}
