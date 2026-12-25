package com.claudeduet.connectors;

/** Where evidence comes from. */
public enum SourceType {

	GMAIL("Gmail"), CALENDAR("Google Calendar");

	private final String label;

	SourceType(String label) {
		this.label = label;
	}

	/** The name for messages. */
	public String label() {
		return label;
	}

}
