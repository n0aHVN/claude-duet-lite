package com.claudeduet.security;

/** Another Google account is already connected. */
public class AccountMismatchException extends RuntimeException {

	public AccountMismatchException() {
		super("Another Google account is already connected");
	}

}
