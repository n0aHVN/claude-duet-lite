package com.claudeduet.security;

/** No usable Google access token. The message never contains a token. */
public class GoogleAccessException extends RuntimeException {

	public enum Reason {

		/** The user must sign in again; retrying does not help. */
		REAUTH_REQUIRED,

		/** Google could not be reached or failed; a later attempt may work. */
		UNAVAILABLE

	}

	private final Reason reason;

	public GoogleAccessException(Reason reason, String message) {
		super(message);
		this.reason = reason;
	}

	public Reason getReason() {
		return reason;
	}

}
