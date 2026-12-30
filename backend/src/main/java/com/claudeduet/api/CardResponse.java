package com.claudeduet.api;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.claudeduet.approval.Card;
import com.claudeduet.approval.Draft;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;

/**
 * An email that waits for the user, or what became of it. {@code answers} is the line of the answered email. The content
 * is null after Google was disconnected.
 */
record CardResponse(UUID id, Kind kind, State state, String recipient, String recipientName, String subject, String text,
		String answers, Warning warning, Instant expiresAt, Instant decidedAt) {

	enum Kind {

		REPLY, NEW_EMAIL

	}

	enum Warning {

		NO_REPLY_ADDRESS

	}

	/** Null without a card. {@code sources} are those of the run that wrote the email. */
	static CardResponse of(Card card, Run run, List<Evidence> sources, ZoneId zone) {
		if (card == null) {
			return null;
		}
		boolean reply = card.action() == Action.SEND_REPLY;
		Draft email = card.email();
		return new CardResponse(card.id(), reply ? Kind.REPLY : Kind.NEW_EMAIL, card.state(),
				(email != null) ? email.recipient() : null, (email != null) ? email.recipientName() : null,
				(email != null) ? email.subject() : null, (email != null) ? email.text() : null,
				(reply && !sources.isEmpty()) ? FoundEntries.sourceLine(sources.getFirst(), run.getStartedAt(), zone) : null,
				card.noReplyAddress() ? Warning.NO_REPLY_ADDRESS : null, card.expiresAt(), card.decidedAt());
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "CardResponse[" + kind + ", " + state + "]";
	}

}
