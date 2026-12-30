package com.claudeduet.approval;

/** A ticked event as the card showed it when the user pressed the button. Times look like 2026-12-31T10:00. */
public record EventInput(int position, String title, String start, String end, String location) {

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "EventInput[" + position + "]";
	}

}
