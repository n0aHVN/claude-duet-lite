package com.claudeduet.conversation;

/** The conversation does not exist or belongs to another user. The message does not say which of both. */
public class InvalidConversationException extends RuntimeException {

	InvalidConversationException() {
		super("This user has no such conversation");
	}

}
