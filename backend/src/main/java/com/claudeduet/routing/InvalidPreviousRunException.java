package com.claudeduet.routing;

/** The previous run does not exist, belongs to another user, or did not end with a question. */
public class InvalidPreviousRunException extends RuntimeException {

	InvalidPreviousRunException() {
		super("The previous run is not a question that this user can answer");
	}

}
