package com.claudeduet.approval;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import com.claudeduet.approval.EventsDraft.Moved;
import com.claudeduet.persistence.Approval;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.CalendarChange;

/**
 * What the user sees and decides about. {@code email} is null for events, and after Google was disconnected.
 * {@code events} is empty for an email, and after Google was disconnected. {@code decidedAt} is null while the card waits.
 * {@code fromBrief} is true for events that a daily brief found. {@code replaces} is the card that this one corrected, or
 * null.
 */
public record Card(UUID id, UUID runId, Action action, State state, Draft email, List<Event> events, boolean fromBrief,
		UUID replaces, Instant expiresAt, Instant decidedAt) {

	/** {@code moved} is null for a new event. {@code reason} is null unless it was certainly not created or moved. */
	public record Event(int position, String messageId, EventValues values, Moved moved, boolean ticked,
			CalendarChange.State state, CalendarChange.Reason reason) {

		public boolean isMove() {
			return moved != null;
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Event[" + position + ", " + state + "]";
		}

	}

	private static final Pattern NO_REPLY = Pattern.compile("(?i)(no|do[._-]?not)[._-]?reply.*@.*");

	static Card of(Approval approval, Draft email, List<Event> events) {
		return new Card(approval.getId(), approval.getRunId(), approval.getAction(), approval.getState(), email, events,
				approval.isFromBrief(), approval.getReplacesId(), approval.getExpiresAt(), approval.getDecidedAt());
	}

	public boolean hasEvents() {
		return action == Action.CHANGE_CALENDAR;
	}

	/** Whether the user described these events in the chat, so that no email is behind them. */
	public boolean hasOwnEvents() {
		return !events.isEmpty() && events.stream().allMatch(event -> event.messageId() == null);
	}

	List<Event> ticked() {
		return events.stream().filter(Event::ticked).toList();
	}

	/** Whether it is too late to approve this card. */
	boolean isOver(Instant now) {
		return state == State.WAITING && !expiresAt.isAfter(now);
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
