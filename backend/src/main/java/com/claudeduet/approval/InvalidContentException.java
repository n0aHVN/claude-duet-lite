package com.claudeduet.approval;

/** The content of a card cannot be approved like this. The card still waits. */
public class InvalidContentException extends RuntimeException {

	/** {@code code} is {@code INVALID_TEXT} or {@code INVALID_SUBJECT}. */
	InvalidContentException(String code) {
		super(code);
	}

}
