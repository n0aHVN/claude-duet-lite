package com.claudeduet.approval;

import java.util.List;

/**
 * Events that were found in emails and still need a card, in the order of their start. {@code sourceMissing}: the brief
 * that they belong to could not read a source.
 */
public record EventsDraft(boolean fromBrief, boolean sourceMissing, List<Event> events) implements Proposal {

	public static final int MAX_EVENTS = 5;

	/** {@code messageId} is the Gmail ID of the email that announces the event. */
	public record Event(String messageId, EventValues values) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Event[]";
		}

	}

	public EventsDraft {
		events = List.copyOf(events);
		if (events.isEmpty() || events.size() > MAX_EVENTS) {
			throw new IllegalArgumentException("A card has 1 to " + MAX_EVENTS + " events");
		}
	}

	/** For a request in the chat. */
	public static EventsDraft of(Event event) {
		return new EventsDraft(false, false, List.of(event));
	}

}
