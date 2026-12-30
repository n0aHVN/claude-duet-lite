package com.claudeduet.approval;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

import com.claudeduet.persistence.Approval;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;

/**
 * What the user sees and decides about. {@code email} is null after Google was disconnected. {@code decidedAt} is null
 * while the card waits.
 */
public record Card(UUID id, UUID runId, Action action, State state, Draft email, Instant expiresAt, Instant decidedAt) {

	private static final Pattern NO_REPLY = Pattern.compile("(?i)(no|do[._-]?not)[._-]?reply.*@.*");

	static Card of(Approval approval, Draft email) {
		return new Card(approval.getId(), approval.getRunId(), approval.getAction(), approval.getState(), email,
				approval.getExpiresAt(), approval.getDecidedAt());
	}

	/** Whether nobody is likely to read an answer to this address. */
	public boolean noReplyAddress() {
		return email != null && NO_REPLY.matcher(email.recipient()).matches();
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "Card[" + action + ", " + state + "]";
	}

}
