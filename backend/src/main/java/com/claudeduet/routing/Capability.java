package com.claudeduet.routing;

/** What a request can need. A capability that is not listed here can never become a route. */
public enum Capability {

	GMAIL("gmail", "search and read the user's emails"),

	CALENDAR("calendar", "search and read the user's calendar events");

	private final String id;

	private final String description;

	Capability(String id, String description) {
		this.id = id;
		this.description = description;
	}

	/** The name used in prompts and model answers. */
	public String id() {
		return id;
	}

	public String description() {
		return description;
	}

}
