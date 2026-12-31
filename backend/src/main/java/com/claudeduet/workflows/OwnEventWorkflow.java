package com.claudeduet.workflows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.EventValues;
import com.claudeduet.approval.EventsDraft;
import com.claudeduet.approval.SameMeeting;
import com.claudeduet.common.UserClock;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.workflows.MeetingProposals.Kind;
import com.claudeduet.workflows.MeetingProposals.Note;
import com.claudeduet.workflows.MeetingProposals.Proposals;
import com.claudeduet.workflows.MeetingReader.Change;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import com.claudeduet.workflows.OwnEventReader.Described;
import com.claudeduet.workflows.OwnEventReader.Typed;
import com.claudeduet.workflows.OwnEventReader.Waiting;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Prepares events that the user describes in the chat, or corrects those that wait, and hands them over for a card. It
 * cannot create one. The model that reads the message gets no email, no calendar and no answer of the app. Contract:
 * specs/005-approval-send-reply/contracts/own-event.md
 */
@Component
public class OwnEventWorkflow {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", Locale.ENGLISH);

	private static final String STAYS = "The card stays as it was.";

	/** A waiting event with its card and its place there. */
	private record OnCard(Card card, int position, Waiting event) {
	}

	private final OwnEventReader reader;

	private final EventWorkflow emails;

	private final MeetingProposals proposals;

	private final ApprovalService approvals;

	private final GoogleConnectionService connections;

	private final RunRepository runs;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	OwnEventWorkflow(OwnEventReader reader, EventWorkflow emails, MeetingProposals proposals, ApprovalService approvals,
			GoogleConnectionService connections, RunRepository runs, ModelCallRecorder recorder, AuditTrail audit,
			@Value("${app.time-zone}") String zone) {
		this.reader = reader;
		this.emails = emails;
		this.proposals = proposals;
		this.approvals = approvals;
		this.connections = connections;
		this.runs = runs;
		this.recorder = recorder;
		this.audit = audit;
		this.clock = UserClock.of(zone);
	}

	/**
	 * {@code continues} is whether the message belongs to the conversation before it. Otherwise it stands alone.
	 * @throws com.claudeduet.llm.ModelException when the model gives no answer or a limit of the run is reached
	 */
	public Outcome run(Run run, boolean continues, RunBudget budget) {
		if (connections.findUsable(run.getUserId(), GoogleConnectionService.CALENDAR_WRITE_SCOPE).isEmpty()) {
			return EventWorkflow.creatingNotAllowed();
		}
		Instant now = budget.now(clock).truncatedTo(ChronoUnit.SECONDS);
		List<OnCard> waiting = waiting(approvals.waitingOwnEvents(run.getConversationId()));
		List<Run> before = continues ? before(run) : List.of();

		long start = System.nanoTime();
		List<Described> described = reader.read(new Typed(earlier(before, waiting), run.getRequest()),
				waiting.stream().map(OnCard::event).toList(), now, clock.getZone(), recorder.forRun(run.getId()), budget)
			.orElse(null);
		audit.stage(run.getId(), "READ_OWN_EVENTS", (described != null) ? "DONE" : "FAILED", null,
				Map.of("events", (described != null) ? described.size() : 0), Duration.ofNanos(System.nanoTime() - start));
		if (described == null) {
			return new Outcome(Status.FAILED, Outcome.STAGE_FAILED, "I could not prepare the event. Please try again.");
		}
		if (described.isEmpty()) {
			return waiting.isEmpty() ? question("What should I add to your calendar? Tell me what it is, the day and the start.")
					: useCard();
		}

		List<String> lines = new ArrayList<>(described.stream().filter(event -> event.kind() != OwnEventReader.Kind.SINGLE)
			.map(OwnEventWorkflow::notSingle)
			.toList());
		List<Described> single = described.stream().filter(event -> event.kind() == OwnEventReader.Kind.SINGLE).toList();
		List<Described> corrections = single.stream().filter(event -> event.changes() != null).toList();
		List<Described> added = single.stream()
			.filter(event -> event.changes() == null && waiting.stream().noneMatch(one -> isSame(event, one.event().values())))
			.toList();
		Source source = new Source("message", null, null, null, now, run.getRequest());
		if (!corrections.isEmpty()) {
			return correct(run, corrections, added, waiting, lines, source, now, budget);
		}
		if (added.isEmpty()) {
			return lines.isEmpty() ? useCard() : noEvent(lines);
		}
		boolean answers = !before.isEmpty() && TypedAddresses.isQuestion(before.getFirst());
		if (!answers && added.size() == single.size() && lines.isEmpty()
				&& added.stream().allMatch(event -> event.date() == null && event.start() == null)) {
			Optional<Outcome> email = emails.search(run, budget);
			if (email.isPresent()) {
				return email.get();
			}
		}
		Proposals prepared = prepare(run, added, lines, source, now, budget);
		return prepared.events().isEmpty() ? without(prepared, lines)
				: card("I prepared " + ((prepared.events().size() == 1) ? "an event" : prepared.events().size() + " events")
						+ " from your message.", lines, null, prepared.events());
	}

	/** A new card takes the place of the old one only when every correction fits. */
	private Outcome correct(Run run, List<Described> corrections, List<Described> added, List<OnCard> waiting, List<String> lines,
			Source source, Instant now, RunBudget budget) {
		if (waiting.isEmpty()) {
			return noEvent(List.of("No event of yours waits for approval any more, so I changed nothing. I cannot change an event"
					+ " that is in your calendar. Describe it again if I should prepare a new one."));
		}
		Map<OnCard, Described> changes = new HashMap<>();
		for (Described correction : corrections) {
			OnCard meant = waiting.stream()
				.filter(one -> waiting.size() == 1 || one.event().label().equals(correction.changes()))
				.findFirst()
				.orElse(null);
			if (meant == null || changes.put(meant, correction) != null) {
				return whichOne(waiting);
			}
		}
		if (changes.keySet().stream().map(one -> one.card().id()).distinct().count() > 1) {
			return whichOne(waiting);
		}
		Optional<Described> unsure = changes.values().stream().filter(Described::unsure).findFirst();
		if (unsure.isPresent()) {
			return question("I did not understand the new day or time. " + STAYS + " Please write it like \"Friday at 13:00\".");
		}
		if (changes.entrySet().stream().allMatch(entry -> isUnchanged(entry.getValue())) && added.isEmpty()) {
			return useCard();
		}

		Card old = changes.keySet().iterator().next().card();
		Proposals corrected = proposals.prepare(run.getId(), run.getUserId(), changes.entrySet()
			.stream()
			.map(entry -> merged(entry.getKey().event().values(), entry.getValue(), source))
			.toList(), false, now, budget);
		if (corrected.events().size() < changes.size()) {
			corrected.notes().stream().map(EventText.ENGLISH::line).forEach(lines::add);
			lines.add(STAYS);
			return corrected.has(Kind.CALENDAR_UNREADABLE) ? unreadable(lines) : noEvent(lines);
		}
		List<EventsDraft.Event> events = new ArrayList<>(waiting.stream()
			.filter(one -> one.card().id().equals(old.id()) && !changes.containsKey(one))
			.map(one -> new EventsDraft.Event(null, one.event().values()))
			.toList());
		events.addAll(corrected.events());
		if (!added.isEmpty()) {
			for (EventsDraft.Event event : prepare(run, added, lines, source, now, budget).events()) {
				if (events.size() < EventsDraft.MAX_EVENTS) {
					events.add(event);
				}
				else {
					lines.add("The card is full, so I left out \"" + event.values().title() + "\". Ask me to add it.");
				}
			}
		}
		events.sort(Comparator.comparing(event -> event.values().start()));
		return card("I corrected the card.", lines, old.id(), events);
	}

	/** Adds a line for every event that cannot be on the card. */
	private Proposals prepare(Run run, List<Described> added, List<String> lines, Source source, Instant now, RunBudget budget) {
		added.stream().filter(event -> event.title() == null).forEach(event -> lines.add("What should I call the event"
				+ ((event.date() != null) ? " on " + DAY.format(event.date()) : "") + "? Tell me its name, the day and the start."));
		Proposals prepared = proposals.prepare(run.getId(), run.getUserId(), added.stream()
			.filter(event -> event.title() != null)
			.map(event -> new Found(source, event.title(), event.date(), event.start(), event.end(), false, event.location(), Change.NEW,
					null, null))
			.toList(), false, now, budget);
		prepared.notes().stream().map(OwnEventWorkflow::line).forEach(lines::add);
		return prepared;
	}

	/** A new start or day keeps the length, unless the message names an end. */
	private static Found merged(EventValues old, Described correction, Source source) {
		LocalDate date = (correction.date() != null) ? correction.date() : old.start().toLocalDate();
		LocalTime start = (correction.start() != null) ? correction.start() : old.start().toLocalTime();
		LocalTime end = (correction.end() != null) ? correction.end()
				: old.endIsDefault() ? null : start.plus(Duration.between(old.start(), old.end()));
		return new Found(source, (correction.title() != null) ? correction.title() : old.title(), date, start, end, false,
				(correction.location() != null) ? correction.location() : old.location().isEmpty() ? null : old.location(), Change.NEW,
				null, null);
	}

	private static boolean isUnchanged(Described correction) {
		return Stream.of(correction.title(), correction.date(), correction.start(), correction.end(), correction.location())
			.allMatch(value -> value == null);
	}

	/** The model sometimes lists a waiting event again as a new one. */
	private static boolean isSame(Described event, EventValues waiting) {
		return event.title() != null && SameMeeting.sameTitle(event.title(), waiting.title())
				&& (event.date() == null || event.date().equals(waiting.start().toLocalDate()))
				&& (event.start() == null || event.start().equals(waiting.start().toLocalTime()));
	}

	private static List<OnCard> waiting(List<Card> cards) {
		List<OnCard> waiting = new ArrayList<>();
		for (Card card : cards) {
			for (Card.Event event : card.events()) {
				waiting.add(new OnCard(card, event.position(), new Waiting("W" + (waiting.size() + 1), event.values())));
			}
		}
		return waiting;
	}

	/** Newest first, without this message. */
	private List<Run> before(Run run) {
		return (run.getConversationId() == null) ? List.of()
				: runs.findTop50ByConversationIdAndRequestIsNotNullAndStatusIsNotNullOrderByStartedAtDesc(run.getConversationId())
					.stream()
					.filter(earlier -> !earlier.getId().equals(run.getId()))
					.toList();
	}

	/**
	 * What the user wrote before, as far as this message can complete it: messages that led to a question or to a waiting
	 * card, which can ask for a missing time too. Never an answer of the app, because that can hold words of emails.
	 */
	private static List<String> earlier(List<Run> before, List<OnCard> waiting) {
		Set<UUID> withCard = waiting.stream().map(one -> one.card().runId()).collect(Collectors.toSet());
		return before.stream()
			.takeWhile(run -> TypedAddresses.isQuestion(run) || withCard.contains(run.getId()))
			.map(Run::getRequest)
			.toList()
			.reversed();
	}

	private static String notSingle(Described event) {
		return ((event.title() != null) ? "I left out \"" + event.title() + "\": " : "")
				+ "I can only prepare a single event with a start time, not "
				+ ((event.kind() == OwnEventReader.Kind.REPEATED) ? "a repeated one." : "one for a whole day.")
				+ " Please add it yourself in Google Calendar.";
	}

	private static String line(Note note) {
		Found event = note.meeting();
		if (note.kind() != Kind.UNCLEAR) {
			return EventText.ENGLISH.line(note);
		}
		if (event.date() != null) {
			return "What time does \"" + event.title() + "\" start on " + DAY.format(event.date()) + "?";
		}
		return (event.start() != null) ? "On which day is \"" + event.title() + "\"?"
				: "When is \"" + event.title() + "\"? Tell me the day and the start.";
	}

	private static Outcome without(Proposals prepared, List<String> lines) {
		return prepared.has(Kind.CALENDAR_UNREADABLE) ? unreadable(lines)
				: (prepared.has(Kind.UNCLEAR) || prepared.notes().isEmpty()) ? question(text(lines)) : noEvent(lines);
	}

	private static Outcome whichOne(List<OnCard> waiting) {
		return question("Which event should I change? Please correct one card at a time." + waiting.stream()
			.map(one -> "\n- " + one.event().values().title() + ", " + DAY.format(one.event().values().start()) + " "
					+ one.event().values().start().toLocalTime())
			.collect(Collectors.joining()));
	}

	private static Outcome card(String done, List<String> lines, UUID replaces, List<EventsDraft.Event> events) {
		return new Outcome(Status.WAITING_APPROVAL, Outcome.APPROVAL_REQUIRED,
				done + " Please check the card. Nothing is created before you press Approve and create."
						+ (lines.isEmpty() ? "" : "\n\n" + text(lines)),
				List.of(), List.of(), new EventsDraft(false, false, replaces, events));
	}

	private static Outcome useCard() {
		return new Outcome(Status.COMPLETED, Outcome.USE_CARD, "Nothing was created yet. Please check the card and press Approve and"
				+ " create there, or tell me what to change.");
	}

	private static Outcome question(String text) {
		return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, text);
	}

	private static Outcome noEvent(List<String> lines) {
		return new Outcome(Status.COMPLETED, Outcome.NO_EVENT, text(lines));
	}

	private static Outcome unreadable(List<String> lines) {
		return new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED, text(lines));
	}

	private static String text(List<String> lines) {
		return String.join("\n", lines);
	}

}
