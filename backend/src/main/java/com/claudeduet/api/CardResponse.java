package com.claudeduet.api;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.claudeduet.approval.Card;
import com.claudeduet.approval.Draft;
import com.claudeduet.approval.EventValues;
import com.claudeduet.approval.EventValues.Overlap;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.CalendarChange;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;

/**
 * An email or events that wait for the user, or what became of them. {@code answers} is the line of the answered email.
 * {@code events} is null for an email. {@code fromBrief}: the card stands below a daily brief, whose text stays. {@code replaces} is the card that this one corrected, or null.
 * The content is null, and {@code events} empty, after Google was disconnected.
 */
record CardResponse(UUID id, Kind kind, State state, String recipient, String recipientName, String subject, String text,
		String answers, Warning warning, List<Event> events, boolean fromBrief, UUID replaces, Instant expiresAt, Instant decidedAt) {

	enum Kind {

		REPLY, NEW_EMAIL, EVENTS

	}

	enum Warning {

		NO_REPLY_ADDRESS

	}

	enum EventKind {

		CREATE, MOVE

	}

	/**
	 * One event of the card. {@code source} is the line of its email, null when the user described the event, and {@code sourcePosition} its number among the sources
	 * of the run, both null when it is unknown. {@code oldStart} and {@code oldEnd} are the time before a move, null for a new event.
	 * {@code reason} is null unless it was certainly not created or moved.
	 */
	record Event(int position, EventKind kind, boolean ticked, String title, LocalDateTime start, LocalDateTime end,
			LocalDateTime oldStart, LocalDateTime oldEnd, String zone,
			boolean endIsDefault, String location, String description, String source, Integer sourcePosition,
			List<Overlap> overlaps, CalendarChange.State state, CalendarChange.Reason reason) {

		static Event of(Card.Event event, Run run, List<Evidence> sources, ZoneId zone) {
			EventValues values = event.values();
			Evidence source = sources.stream().filter(one -> one.getProviderId().equals(event.messageId())).findFirst().orElse(null);
			return new Event(event.position(), event.isMove() ? EventKind.MOVE : EventKind.CREATE, event.ticked(),
					values.title(), values.start(), values.end(), values.oldStart(), values.oldEnd(),
					values.zone(), values.endIsDefault(), values.location(), values.description(),
					(source != null) ? FoundEntries.sourceLine(source, run.getStartedAt(), zone) : null,
					(source != null) ? source.getKey().position() : null, values.overlaps(), event.state(), event.reason());
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Event[" + position + ", " + state + "]";
		}

	}

	/** Null without a card. {@code sources} are those of the run that prepared it. */
	static CardResponse of(Card card, Run run, List<Evidence> sources, ZoneId zone) {
		if (card == null) {
			return null;
		}
		if (card.hasEvents()) {
			return new CardResponse(card.id(), Kind.EVENTS, card.state(), null, null, null, null, null, null,
					card.events().stream().map(event -> Event.of(event, run, sources, zone)).toList(), card.fromBrief(),
					card.replaces(), card.expiresAt(), card.decidedAt());
		}
		boolean reply = card.action() == Action.SEND_REPLY;
		Draft email = card.email();
		return new CardResponse(card.id(), reply ? Kind.REPLY : Kind.NEW_EMAIL, card.state(),
				(email != null) ? email.recipient() : null, (email != null) ? email.recipientName() : null,
				(email != null) ? email.subject() : null, (email != null) ? email.text() : null,
				(reply && !sources.isEmpty()) ? FoundEntries.sourceLine(sources.getFirst(), run.getStartedAt(), zone) : null,
				card.noReplyAddress() ? Warning.NO_REPLY_ADDRESS : null, null, false, null, card.expiresAt(), card.decidedAt());
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "CardResponse[" + kind + ", " + state + "]";
	}

}
