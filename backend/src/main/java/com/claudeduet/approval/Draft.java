package com.claudeduet.approval;

import com.claudeduet.persistence.Approval.Action;

/**
 * An email that was written and still needs a card. {@code messageId} and {@code threadId} belong to the answered email;
 * both are null for a new email. {@code recipientName} can be null.
 */
public record Draft(String messageId, String threadId, String recipient, String recipientName, String subject,
		String text) implements Proposal {

	public Action action() {
		return (messageId != null) ? Action.SEND_REPLY : Action.SEND_NEW_EMAIL;
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "Draft[" + action() + "]";
	}

}
