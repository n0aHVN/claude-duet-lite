package com.claudeduet.workflows;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Busy;
import com.claudeduet.approval.EventCalendar;
import com.claudeduet.approval.EventRules;
import com.claudeduet.approval.EventRules.Problem;
import com.claudeduet.approval.EventToMove;
import com.claudeduet.approval.EventToMove.Result;
import com.claudeduet.approval.EventToMove.Wanted;
import com.claudeduet.approval.EventValues;
import com.claudeduet.approval.EventsDraft;
import com.claudeduet.approval.EventsDraft.Moved;
import com.claudeduet.approval.ExistingEvent;
import com.claudeduet.approval.SameMeeting;
import com.claudeduet.connectors.gmail.OutgoingMessage;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.workflows.MeetingReader.Change;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Decides without a model which of the meetings found in emails, or described by the user, become proposed events, and what the user is told about
 * the others. It only reads the calendar. See specs/005-approval-send-reply/research.md, R14 and R17
 */
@Component
class MeetingProposals {

	private static final Duration DEFAULT_LENGTH = Duration.ofMinutes(60);

	private static final int MAX_SUBJECT = 200;

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private static final Comparator<Found> BY_START = Comparator
		.comparing(Found::date, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
		.thenComparing(Found::start, Comparator.nullsLast(Comparator.<LocalTime>naturalOrder()));

	/** Why a meeting is not on the card. {@code MOVED}: its event must not be moved, or could not be looked for. {@code SEVERAL}: more than one event of the calendar fits. {@code MORE}: the card is full. */
	enum Kind {

		MOVED, SEVERAL, CANCELLED, UNCLEAR, ALREADY_THERE, OVER, NOT_POSSIBLE, CALENDAR_UNREADABLE, MORE

	}

	/** {@code several} are the events that the user has to choose from, only for that kind. */
	record Note(Kind kind, Found meeting, List<Busy> several) {

		Note(Kind kind, Found meeting) {
			this(kind, meeting, List.of());
		}

	}

	/** {@code events} are at most {@value EventsDraft#MAX_EVENTS}, in the order of their start. */
	record Proposals(List<EventsDraft.Event> events, List<Note> notes) {

		boolean has(Kind kind) {
			return notes.stream().anyMatch(note -> note.kind() == kind);
		}

	}

	/** A meeting that can go on a card. {@code moved} is null for a new event. */
	private record Fit(Found meeting, EventValues values, Moved moved) {
	}

	private final ApprovalService approvals;

	private final EventCalendar calendar;

	private final EventToMove toMove;

	private final Duration longestRead;

	MeetingProposals(ApprovalService approvals, EventCalendar calendar, EventToMove toMove, @Value("${app.mcp.timeout}") Duration longestRead) {
		this.approvals = approvals;
		this.calendar = calendar;
		this.toMove = toMove;
		this.longestRead = longestRead;
	}

	/**
	 * {@code fromBrief}: meetings that the user denied or left out before are not proposed again.
	 * @throws ModelException when no time is left to read the calendar
	 */
	Proposals prepare(UUID runId, UUID userId, List<Found> found, boolean fromBrief, Instant now, RunBudget budget) {
		return prepare(runId, userId, found, fromBrief, null, now, budget);
	}

	/** {@code answer}: what the user said when several events of the calendar fitted, or null. */
	Proposals prepare(UUID runId, UUID userId, List<Found> found, boolean fromBrief, String answer, Instant now,
			RunBudget budget) {
		List<Found> meetings = newest(found);
		List<EventsDraft.Event> unwanted = fromBrief
				? approvals.unwanted(userId, meetings.stream().map(meeting -> meeting.email().messageId()).distinct().toList())
				: List.of();
		Map<LocalDate, Optional<List<Busy>>> days = new HashMap<>();
		List<Fit> fits = new ArrayList<>();
		List<Note> notes = new ArrayList<>();
		for (Found meeting : meetings.stream().sorted(BY_START).toList()) {
			if (unwanted.stream().anyMatch(event -> isAgain(event, meeting))) {
				continue;
			}
			LocalDateTime start = start(meeting);
			LocalDateTime end = (start != null) ? end(meeting, start) : null;
			Kind kind = kind(meeting, start, end, now);
			if (kind != null && kind != Kind.MOVED) {
				notes.add(new Note(kind, meeting));
				continue;
			}
			Optional<List<Busy>> busy = busy(runId, start, end, days, budget);
			if (kind == Kind.MOVED) {
				if (busy.isEmpty()) {
					notes.add(new Note(Kind.MOVED, meeting));
					continue;
				}
				checkTime(budget);
				Result old = toMove.find(runId, new Wanted(meeting.title(), meeting.oldDate(), meeting.oldStart(), start), busy.get(),
						answer, LocalDateTime.ofInstant(now, calendar.zone()));
				if (old.kind() == EventToMove.Kind.ONE) {
					move(runId, meeting, old, start, days, now, budget).ifPresentOrElse(fits::add,
							() -> notes.add(new Note(Kind.NOT_POSSIBLE, meeting)));
					continue;
				}
				if (old.kind() != EventToMove.Kind.NONE) {
					notes.add(note(meeting, old));
					continue;
				}
				// No event has the old time, so the meeting is new for this calendar
			}
			EventValues values = new EventValues(meeting.title(), start, end, calendar.zone().getId(), meeting.location(),
					description(meeting.email()), meeting.end() == null,
					busy.map(events -> SameMeeting.overlaps(events, start, end)).orElse(List.of()));
			if (busy.isPresent() && SameMeeting.isIn(busy.get(), values)) {
				notes.add(new Note(Kind.ALREADY_THERE, meeting));
			}
			else if (busy.isEmpty()) {
				notes.add(new Note(Kind.CALENDAR_UNREADABLE, meeting));
			}
			else {
				fits.add(new Fit(meeting, values, null));
			}
		}
		fits.stream().skip(EventsDraft.MAX_EVENTS).forEach(fit -> notes.add(new Note(Kind.MORE, fit.meeting())));
		return new Proposals(fits.stream()
			.limit(EventsDraft.MAX_EVENTS)
			.map(fit -> new EventsDraft.Event(fit.meeting().email().messageId(), fit.values(), fit.moved()))
			.toList(), notes);
	}

	/** The event keeps its title, and its length when the email names no new end. Empty when it cannot have this time. */
	private Optional<Fit> move(UUID runId, Found meeting, Result old, LocalDateTime start,
			Map<LocalDate, Optional<List<Busy>>> days, Instant now, RunBudget budget) {
		ExistingEvent event = old.event();
		LocalDateTime end = (meeting.end() != null) ? end(meeting, start)
				: start.plus(Duration.between(event.start(), event.end()));
		if (EventRules.checkTimes(start, end, calendar.zone(), now).isPresent()) {
			return Optional.empty();
		}
		Moved moved = new Moved(event.id(), event.version());
		return Optional.of(new Fit(meeting, new EventValues(old.title(), start, end, calendar.zone().getId(), "",
				description(meeting.email()), false,
				busy(runId, start, end, days, budget).map(events -> SameMeeting.overlaps(events, start, end, moved)).orElse(List.of()),
				event.start(), event.end()), moved));
	}

	private static Note note(Found meeting, Result old) {
		return switch (old.kind()) {
			case SEVERAL -> new Note(Kind.SEVERAL, meeting, old.several());
			case ALREADY_MOVED -> new Note(Kind.ALREADY_THERE, meeting);
			case NOT_MOVABLE -> new Note(Kind.MOVED, meeting.movedFrom(old.event().start()));
			case UNREADABLE -> new Note(Kind.MOVED, meeting);
			case ONE, NONE -> throw new IllegalArgumentException("Belongs on the card: " + old.kind());
		};
	}

	/** Null when the meeting can be proposed, as far as the calendar allows it. */
	private Kind kind(Found meeting, LocalDateTime start, LocalDateTime end, Instant now) {
		if (meeting.date() != null && meeting.date().isBefore(now.atZone(calendar.zone()).toLocalDate())) {
			return Kind.OVER;
		}
		if (meeting.change() == Change.CANCELLED) {
			return Kind.CANCELLED;
		}
		if (start == null) {
			return Kind.UNCLEAR;
		}
		Problem problem = EventRules.check(meeting.title(), start, end, meeting.location(), calendar.zone(), now).orElse(null);
		if (problem != null) {
			return (problem == Problem.IN_THE_PAST) ? Kind.OVER : Kind.NOT_POSSIBLE;
		}
		return (meeting.change() == Change.MOVED) ? Kind.MOVED : null;
	}

	private static LocalDateTime start(Found meeting) {
		return (meeting.date() != null && meeting.start() != null) ? meeting.date().atTime(meeting.start()) : null;
	}

	/** An end before the start is on the next day, such as 22:00 to 01:00. */
	private static LocalDateTime end(Found meeting, LocalDateTime start) {
		if (meeting.end() == null) {
			return start.plus(DEFAULT_LENGTH);
		}
		LocalDateTime end = meeting.date().atTime(meeting.end());
		return end.isBefore(start) ? end.plusDays(1) : end;
	}

	/** Reads each day once. */
	private Optional<List<Busy>> busy(UUID runId, LocalDateTime start, LocalDateTime end,
			Map<LocalDate, Optional<List<Busy>>> days, RunBudget budget) {
		boolean oneDay = !end.isAfter(start.toLocalDate().plusDays(1).atStartOfDay());
		if (oneDay && days.containsKey(start.toLocalDate())) {
			return days.get(start.toLocalDate());
		}
		checkTime(budget);
		Optional<List<Busy>> events = calendar.around(runId, start, end);
		if (oneDay) {
			days.put(start.toLocalDate(), events);
		}
		return events;
	}

	private void checkTime(RunBudget budget) {
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read the calendar");
		}
	}

	private static boolean isAgain(EventsDraft.Event unwanted, Found meeting) {
		return unwanted.messageId().equals(meeting.email().messageId())
				&& (unwanted.values().start().equals(start(meeting)) || SameMeeting.sameTitle(unwanted.values().title(), meeting.title()));
	}

	/** Two emails can be about one meeting. Then the newest one counts. */
	private static List<Found> newest(List<Found> found) {
		List<Found> kept = new ArrayList<>();
		found.stream()
			.sorted(Comparator.comparing((Found meeting) -> meeting.email().sentAt(), Comparator.nullsFirst(Comparator.naturalOrder())))
			.forEach(newer -> {
				Found older = kept.stream().filter(one -> same(newer, one)).findFirst().orElse(null);
				if (older == null) {
					kept.add(newer);
				}
				else if (!keepsMore(older, newer)) {
					kept.set(kept.indexOf(older), newer);
				}
			});
		return kept;
	}

	/** A reminder such as "see you at Alpha" must not hide the time, or that the meeting was moved. */
	private static boolean keepsMore(Found older, Found newer) {
		return newer.change() == Change.NEW && start(older) != null && older.change() != Change.CANCELLED
				&& (start(newer) == null || older.change() == Change.MOVED);
	}

	private static boolean same(Found newer, Found older) {
		if (newer.email().equals(older.email())) {
			return newer.title().equals(older.title()) && fits(newer.date(), older.date()) && fits(newer.start(), older.start());
		}
		// What a move names as the time before is the time of the older email
		boolean moved = newer.change() == Change.MOVED;
		return SameMeeting.similarTitle(newer.title(), older.title())
				&& ((fits(newer.date(), older.date()) && fits(newer.start(), older.start()))
						|| (moved && fits(newer.oldDate(), older.date()) && fits(newer.oldStart(), older.start())));
	}

	/** An unknown value fits every other one. */
	private static boolean fits(Object one, Object other) {
		return one == null || other == null || one.equals(other);
	}

	/** Written by code, so that no text of an email gets into the calendar except its subject. */
	private String description(Source email) {
		if (email.messageId() == null) {
			return "From your message in the chat, " + DAY.format(email.sentAt().atZone(calendar.zone())) + ".";
		}
		String sender = OutgoingMessage.address(email.sender())
			.map(address -> address.name().isEmpty() ? address.address() : address.name())
			.orElse("an unknown sender");
		String subject = (email.subject() != null) ? email.subject().replaceAll("\\p{Cntrl}+", " ").strip() : "";
		return "From " + (subject.isEmpty() ? "an email" : "the email \"" + subject.substring(0, Math.min(MAX_SUBJECT, subject.length())) + "\"")
				+ " of " + sender
				+ ((email.sentAt() != null) ? ", " + DAY.format(email.sentAt().atZone(calendar.zone())) : "") + ".";
	}

}
