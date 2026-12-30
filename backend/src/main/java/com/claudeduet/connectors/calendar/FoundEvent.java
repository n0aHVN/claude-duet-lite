package com.claudeduet.connectors.calendar;

/**
 * One event found by its ID, with what decides whether it may be moved. {@code version} is Google's name for its present
 * state and changes with every change. {@code start} and {@code end} are dates for an event of whole days, otherwise times
 * with an offset. {@code guests}: other people or rooms are invited, or Google does not name them all.
 */
public record FoundEvent(String version, String start, String end, boolean allDay, boolean createdByUser, boolean guests,
		boolean repeated) {

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "FoundEvent[]";
	}

}
