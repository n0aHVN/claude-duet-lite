package com.claudeduet.approval;

import java.time.LocalDateTime;

/** An event of the calendar as it is now, in the time zone of the user. {@code version} changes with every change of it. */
public record ExistingEvent(String id, String version, LocalDateTime start, LocalDateTime end, boolean allDay,
		boolean createdByUser, boolean guests, boolean repeated) {

	/** The rules of FR-044: nobody else is affected, and only this one date of it exists. */
	boolean canBeMoved(LocalDateTime now) {
		return createdByUser && !guests && !repeated && !allDay && end.isAfter(now) && !version.isEmpty();
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "ExistingEvent[]";
	}

}
