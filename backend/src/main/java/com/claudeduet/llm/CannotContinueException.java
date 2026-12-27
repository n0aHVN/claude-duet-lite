package com.claudeduet.llm;

/** A saved step does not fit this version of the app, so the run cannot go on. */
public class CannotContinueException extends RuntimeException {

	public CannotContinueException(String message) {
		super(message);
	}

}
