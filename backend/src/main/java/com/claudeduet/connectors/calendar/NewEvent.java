package com.claudeduet.connectors.calendar;

import java.time.ZonedDateTime;

/** Everything that a created event holds. There is no place for guests. {@code location} can be empty. */
public record NewEvent(String title, ZonedDateTime start, ZonedDateTime end, String location, String description) {

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "NewEvent[]";
	}

}
