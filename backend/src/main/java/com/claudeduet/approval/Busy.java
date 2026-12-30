package com.claudeduet.approval;

import java.time.LocalDateTime;

/**
 * An event that is in the calendar, in the time zone of the user. {@code id} is what Google calls it. One of whole days
 * starts at 00:00 of its first day.
 */
public record Busy(String id, String title, LocalDateTime start, LocalDateTime end, boolean allDay) {

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "Busy[]";
	}

}
