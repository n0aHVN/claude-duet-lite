package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.claudeduet.approval.EventRules.Problem;
import com.claudeduet.approval.EventValues.Overlap;
import com.claudeduet.approval.InvalidEventsException.EventProblem;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.calendar.CalendarConnector;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.CalendarChange;
import com.claudeduet.persistence.CalendarChange.Reason;
import org.springframework.stereotype.Service;

/**
 * Creates and moves the approved events of a card, one after the other and each one once, and finds out what became of
 * them. A problem with one does not stop the others. See specs/005-approval-send-reply/research.md, R17, R18 and R22.
 */
@Service
public class EventMaker {

	/** After this time no further event is started. The approval ends then too. */
	private static final Duration LONGEST = Duration.ofSeconds(60);

	/** With these answers the event was certainly not created or moved. */
	private static final Set<String> REFUSED = Set.of(Code.INVALID_ARGUMENTS.name(), Code.NOT_FOUND.name(),
			Code.INVALID_TOOL.name());

	/** {@code problem} is null when the values can be approved. {@code checked}: the calendar could be read. */
	public record EventCheck(int position, Problem problem, boolean checked, List<Overlap> overlaps) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "EventCheck[" + position + "]";
		}

	}

	private final ApprovalService approvals;

	private final ToolExecutor tools;

	private final EventCalendar calendar;

	/** The cards that this process is working on right now. */
	private final Set<UUID> running = ConcurrentHashMap.newKeySet();

	EventMaker(ApprovalService approvals, ToolExecutor tools, EventCalendar calendar) {
		this.approvals = approvals;
		this.tools = tools;
		this.calendar = calendar;
	}

	/**
	 * Returns after every result is known. A card that was decided before, or whose time is over, is returned as it is.
	 * Empty when the user has no such card.
	 * @param ticked the events that the user wants, as the card showed them
	 * @throws InvalidEventsException when they cannot be created like this; the card still waits
	 */
	public Optional<Card> approve(UUID userId, UUID id, List<EventInput> ticked) {
		Card card = approvals.find(userId, id).orElse(null);
		if (card == null) {
			return Optional.empty();
		}
		if (card.state() == State.WAITING && !card.events().isEmpty()) {
			Map<Integer, EventValues> values = card.isOver(Instant.now()) ? Map.of() : check(card, ticked);
			running.add(id);
			try {
				if (approvals.approve(card, values)) {
					make(approvals.find(userId, id).orElseThrow());
				}
			}
			finally {
				running.remove(id);
			}
		}
		return approvals.find(userId, id);
	}

	private Map<Integer, EventValues> check(Card card, List<EventInput> ticked) {
		if (ticked.isEmpty()) {
			throw new InvalidEventsException(List.of(new EventProblem(null, Problem.NOTHING_TICKED)));
		}
		Map<Integer, EventValues> values = new LinkedHashMap<>();
		List<EventProblem> problems = new ArrayList<>();
		for (EventInput input : ticked) {
			Card.Event event = find(card, input.position());
			Problem problem = (event == null || values.containsKey(input.position())) ? Problem.UNKNOWN_POSITION
					: problem(event, input).orElse(null);
			if (problem != null) {
				problems.add(new EventProblem(input.position(), problem));
				continue;
			}
			values.put(input.position(), event.values()
				.edited(event.isMove() ? input.title() : input.title().strip(), EventRules.time(input.start()), EventRules.time(input.end()),
						(input.location() != null) ? input.location().strip() : ""));
		}
		if (!problems.isEmpty()) {
			throw new InvalidEventsException(problems);
		}
		return values;
	}

	private static Card.Event find(Card card, int position) {
		return card.events().stream().filter(event -> event.position() == position).findFirst().orElse(null);
	}

	/** An event that is moved keeps its title and place, so another one is a mistake and not something to leave out. */
	private Optional<Problem> problem(Card.Event event, EventInput input) {
		if (event.isMove()) {
			boolean same = event.values().title().equals(input.title())
					&& event.values().location().equals((input.location() != null) ? input.location() : "");
			return !same ? Optional.of(Problem.NOT_EDITABLE)
					: EventRules.checkTimes(EventRules.time(input.start()), EventRules.time(input.end()), calendar.zone(), Instant.now());
		}
		return EventRules.check(input.title(), EventRules.time(input.start()), EventRules.time(input.end()), input.location(),
				calendar.zone(), Instant.now());
	}

	/** Checks changed values for the page. Nothing is saved and nothing changes. Empty when no such card waits. */
	public Optional<List<EventCheck>> look(UUID userId, UUID id, List<EventInput> events) {
		return approvals.find(userId, id)
			.filter(card -> card.state() == State.WAITING && !card.events().isEmpty())
			.map(card -> events.stream().limit(EventsDraft.MAX_EVENTS).map(input -> look(card, input)).toList());
	}

	private EventCheck look(Card card, EventInput input) {
		Card.Event event = find(card, input.position());
		Problem problem = (event == null) ? Problem.UNKNOWN_POSITION : problem(event, input).orElse(null);
		LocalDateTime start = EventRules.time(input.start());
		LocalDateTime end = EventRules.time(input.end());
		if (EventRules.checkTimes(start, end, calendar.zone(), Instant.now()).isPresent()) {
			return new EventCheck(input.position(), problem, false, List.of());
		}
		Optional<List<Busy>> busy = calendar.around(card.runId(), start, end);
		return new EventCheck(input.position(), problem, busy.isPresent(),
				busy.map(events -> SameMeeting.overlaps(events, start, end, (event != null) ? event.moved() : null)).orElse(List.of()));
	}

	private void make(Card card) {
		for (Card.Event event : card.ticked()) {
			make(card, event);
		}
		approvals.ended(card.id());
	}

	private void make(Card card, Card.Event event) {
		Reason reason = reasonAgainst(card, event);
		if (reason != null) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.NOT_DONE, reason);
			return;
		}
		approvals.started(card.id(), event.position());
		ToolResult result = event.isMove() ? move(card, event) : create(card, event);
		if (!result.error()) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.DONE, null);
		}
		else if (Code.PERMISSION_DENIED.name().equals(result.errorCode())) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.NOT_DONE, Reason.NO_PERMISSION);
		}
		else if (Code.CHANGED_MEANWHILE.name().equals(result.errorCode())
				|| (event.isMove() && Code.NOT_FOUND.name().equals(result.errorCode()))) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.NOT_DONE, Reason.EVENT_CHANGED);
		}
		else if (REFUSED.contains(result.errorCode())) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.NOT_DONE, Reason.REFUSED);
		}
		else {
			// Not there yet does not mean that it never comes, so only a found event is certain
			boolean there = event.isMove() ? hasNewTime(card, event) : wasFound(findCreated(card, event));
			approvals.ended(card.id(), event.position(), there ? CalendarChange.State.DONE : CalendarChange.State.UNKNOWN, null);
		}
	}

	private ToolResult create(Card card, Card.Event event) {
		EventValues values = event.values();
		return tools.callApproved(card.runId(), ToolDefinitions.CALENDAR_CREATE,
				Map.of("approval_id", card.id().toString(), "position", event.position(), "title", values.title(), "start",
						values.start().toString(), "end", values.end().toString(), "time_zone", values.zone(), "location",
						values.location(), "description", values.description()));
	}

	/** Google compares the version, so an event that is no longer as on the card stays as it is (FR-047). */
	private ToolResult move(Card card, Card.Event event) {
		EventValues values = event.values();
		return tools.callApproved(card.runId(), ToolDefinitions.CALENDAR_MOVE,
				Map.of("approval_id", card.id().toString(), "position", event.position(), "event_id", event.moved().eventId(),
						"version", event.moved().version(), "start", values.start().toString(), "end", values.end().toString(),
						"time_zone", values.zone()));
	}

	private ToolResult findCreated(Card card, Card.Event event) {
		return tools.findEvent(card.runId(), CalendarConnector.eventId(card.id(), event.position()));
	}

	private boolean hasNewTime(Card card, Card.Event event) {
		return calendar.find(card.runId(), event.moved().eventId())
			.filter(now -> now.start().equals(event.values().start()) && now.end().equals(event.values().end()))
			.isPresent();
	}

	/** Null when the event can be created or moved. */
	private Reason reasonAgainst(Card card, Card.Event event) {
		if (isLate(card)) {
			return Reason.TOO_LATE;
		}
		if (event.isMove()) {
			return null;
		}
		List<Busy> events = calendar.around(card.runId(), event.values().start(), event.values().end()).orElse(null);
		if (events == null) {
			return Reason.CALENDAR_UNREADABLE;
		}
		if (SameMeeting.isIn(events, event.values())) {
			return Reason.ALREADY_THERE;
		}
		return isLate(card) ? Reason.TOO_LATE : null;
	}

	private static boolean isLate(Card card) {
		return !card.decidedAt().plus(LONGEST).isAfter(Instant.now());
	}

	private static boolean wasFound(ToolResult result) {
		return !result.error() && "OK".equals(result.content().path("status").asString());
	}

	/** Finds out what became of events whose creation or move was interrupted. It changes nothing. */
	public void settle(UUID conversationId) {
		approvals.expire(conversationId);
		for (Card card : approvals.sending(conversationId)) {
			if (card.hasEvents() && !running.contains(card.id()) && isLate(card)) {
				card.ticked().forEach(event -> settle(card, event));
				approvals.ended(card.id());
			}
		}
	}

	private void settle(Card card, Card.Event event) {
		if (event.state() == CalendarChange.State.PROPOSED) {
			approvals.ended(card.id(), event.position(), CalendarChange.State.NOT_DONE, Reason.TOO_LATE);
		}
		else if (event.state() == CalendarChange.State.STARTED && event.isMove()) {
			// With the old time nobody knows whether the request is still on its way
			approvals.ended(card.id(), event.position(),
					hasNewTime(card, event) ? CalendarChange.State.DONE : CalendarChange.State.UNKNOWN, null);
		}
		else if (event.state() == CalendarChange.State.STARTED) {
			ToolResult found = findCreated(card, event);
			boolean there = wasFound(found);
			approvals.ended(card.id(), event.position(), there ? CalendarChange.State.DONE
					: found.error() ? CalendarChange.State.UNKNOWN : CalendarChange.State.NOT_DONE,
					(there || found.error()) ? null : Reason.TOO_LATE);
		}
	}

}
