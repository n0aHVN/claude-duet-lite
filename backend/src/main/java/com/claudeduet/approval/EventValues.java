package com.claudeduet.approval;

import java.time.LocalDateTime;
import java.util.List;

import tools.jackson.databind.json.JsonMapper;

/**
 * What a calendar event will hold. The times are local times of {@code zone}, which is always the one of the user.
 * {@code location} can be empty. {@code description} is written by code. {@code endIsDefault}: the email named no end.
 */
public record EventValues(String title, LocalDateTime start, LocalDateTime end, String zone, String location,
		String description, boolean endIsDefault, List<Overlap> overlaps) {

	/** Another event at the same time. Only a warning. */
	public record Overlap(String title, LocalDateTime start, LocalDateTime end) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Overlap[]";
		}

	}

	public EventValues {
		location = (location != null) ? location : "";
		overlaps = List.copyOf(overlaps);
	}

	/** With what the user typed on the card. */
	EventValues edited(String title, LocalDateTime start, LocalDateTime end, String location) {
		boolean sameTime = start.equals(this.start) && end.equals(this.end);
		return new EventValues(title, start, end, zone, location, description, endIsDefault && sameTime, overlaps);
	}

	String toJson() {
		return JsonMapper.shared().writeValueAsString(this);
	}

	static EventValues ofJson(String json) {
		return JsonMapper.shared().readValue(json, EventValues.class);
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "EventValues[]";
	}

}
