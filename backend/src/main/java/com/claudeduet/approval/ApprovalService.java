package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.approval.EventsDraft.Moved;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.persistence.Approval;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.ApprovalRepository;
import com.claudeduet.persistence.CalendarChange;
import com.claudeduet.persistence.CalendarChange.Reason;
import com.claudeduet.persistence.CalendarChangeRepository;
import com.claudeduet.persistence.OutgoingEmail;
import com.claudeduet.persistence.OutgoingEmailRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.Span.Decision;
import com.claudeduet.security.TokenCipher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The cards and their states. Every change is one update that names the state before it, so of two decisions only one
 * counts. The run of a card gets the result as its reply. Nothing is sent or created here; {@link EmailSender} and
 * {@link EventMaker} do that.
 */
@Service
public class ApprovalService {

	public static final int MAX_TEXT = 2000;

	/** For a new email. A reply keeps the subject of the answered one. */
	public static final int MAX_SUBJECT = 200;

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	/** What the user can approve right now. The order is the one in which the model reads them. */
	public enum Waiting {

		REPLY, NEW_EMAIL, EVENTS_FROM_EMAILS, OWN_EVENTS

	}

	/** How a run ends with this state, and what the user reads. */
	private record End(Status status, String stopReason, String reply) {
	}

	private final ApprovalRepository approvals;

	private final OutgoingEmailRepository emails;

	private final CalendarChangeRepository changes;

	private final RunRepository runs;

	private final TokenCipher cipher;

	private final AuditTrail audit;

	private final Duration validFor;

	ApprovalService(ApprovalRepository approvals, OutgoingEmailRepository emails, CalendarChangeRepository changes,
			RunRepository runs, TokenCipher cipher, AuditTrail audit, @Value("${app.approval.valid-for}") Duration validFor) {
		this.approvals = approvals;
		this.emails = emails;
		this.changes = changes;
		this.runs = runs;
		this.cipher = cipher;
		this.audit = audit;
		this.validFor = validFor;
	}

	/** The run ends in the same transaction. */
	@Transactional
	public Card save(Run run, Proposal proposal) {
		return switch (proposal) {
			case Draft draft -> save(run, draft);
			case EventsDraft draft -> save(run, draft);
		};
	}

	/** Ends the cards of the conversation that still wait and that the new card stands for. */
	private void replace(Run run, Predicate<Approval> older) {
		open(run.getConversationId()).filter(older)
			.toList()
			.forEach(approval -> finish(approval.getId(), State.WAITING, isOver(approval) ? State.EXPIRED : State.REPLACED));
	}

	/**
	 * An email replaces an email. The events of a brief replace those of an earlier brief, corrected events replace their
	 * card, and other events replace nothing.
	 */
	private Card save(Run run, EventsDraft draft) {
		if (draft.fromBrief()) {
			replace(run, Approval::isFromBrief);
		}
		if (draft.replaces() != null) {
			// A card that was approved a moment ago stays as it is
			replace(run, older -> older.getId().equals(draft.replaces()));
		}
		List<String> fingerprints = new ArrayList<>();
		for (EventsDraft.Event event : draft.events()) {
			fingerprints.add(fingerprint(run.getUserId(), run.getId(), fingerprints.size() + 1, event.messageId(), event.moved(),
					event.values()));
		}
		Instant now = Instant.now();
		Approval approval = new Approval(run.getId(), run.getUserId(), Action.CHANGE_CALENDAR,
				Fingerprint.ofCard(run.getUserId(), run.getId(), fingerprints), now, now.plus(validFor));
		approvals.save(draft.fromBrief() ? approval.ofBrief(draft.sourceMissing()) : approval.replacing(draft.replaces()));
		for (int i = 0; i < fingerprints.size(); i++) {
			EventsDraft.Event event = draft.events().get(i);
			Moved moved = event.moved();
			changes.save(new CalendarChange(approval.getId(), i + 1, event.messageId(), (moved != null) ? moved.eventId() : null,
					(moved != null) ? moved.version() : null, cipher.encrypt(event.values().toJson()), fingerprints.get(i)));
		}
		audit.card(run.getId(), Action.CHANGE_CALENDAR.name(), State.WAITING.name(), Decision.ASK,
				Map.of("proposed", fingerprints.size()));
		changes.flush();
		return card(approval);
	}

	private Card save(Run run, Draft draft) {
		replace(run, older -> older.getAction() != Action.CHANGE_CALENDAR);
		Instant now = Instant.now();
		Approval approval = approvals.save(new Approval(run.getId(), run.getUserId(), draft.action(),
				fingerprint(run.getUserId(), run.getId(), draft), now, now.plus(validFor)));
		emails.save(new OutgoingEmail(approval.getId(), draft.messageId(), draft.threadId(), draft.recipient(),
				draft.recipientName(), draft.subject(), cipher.encrypt(draft.text())));
		audit.card(run.getId(), draft.action().name(), State.WAITING.name(), Decision.ASK,
				Map.of("text_length", draft.text().length()));
		return Card.of(approval, draft, List.of());
	}

	public Optional<Card> find(UUID userId, UUID id) {
		return approvals.findByIdAndUserId(id, userId).map(this::card);
	}

	/** By run. The caller has checked that the runs belong to the user. */
	public Map<UUID, Card> ofRuns(Collection<UUID> runIds) {
		return approvals.findByRunIdIn(runIds).stream().map(this::card).collect(Collectors.toMap(Card::runId, Function.identity()));
	}

	/** The email of the conversation that can be approved right now. {@code conversationId} can be null. */
	public Optional<Card> waiting(UUID conversationId) {
		return open(conversationId).filter(ApprovalService::canBeApproved)
			.filter(approval -> approval.getAction() != Action.CHANGE_CALENDAR)
			.map(this::card)
			.findFirst();
	}

	/** What the user can approve in this conversation right now: at most one kind of email, and events. */
	public Set<Waiting> waitingKinds(UUID conversationId) {
		return open(conversationId).filter(ApprovalService::canBeApproved).map(approval -> switch (approval.getAction()) {
			case SEND_REPLY -> Waiting.REPLY;
			case SEND_NEW_EMAIL -> Waiting.NEW_EMAIL;
			case CHANGE_CALENDAR -> card(approval).hasOwnEvents() ? Waiting.OWN_EVENTS : Waiting.EVENTS_FROM_EMAILS;
		}).collect(Collectors.toSet());
	}

	/** The events from emails on the cards of the conversation that can be approved right now. */
	public List<EventsDraft.Event> waitingEvents(UUID conversationId) {
		return waitingCards(conversationId).filter(card -> !card.hasOwnEvents())
			.flatMap(card -> card.events().stream())
			.map(event -> new EventsDraft.Event(event.messageId(), event.values(), event.moved()))
			.toList();
	}

	/** The cards of the conversation with events that the user described and that can be approved right now, oldest first. */
	public List<Card> waitingOwnEvents(UUID conversationId) {
		return waitingCards(conversationId).filter(Card::hasOwnEvents).toList();
	}

	private Stream<Card> waitingCards(UUID conversationId) {
		return open(conversationId).filter(ApprovalService::canBeApproved)
			.sorted(Comparator.comparing(Approval::getCreatedAt))
			.map(this::card);
	}

	/** Events of these emails that the user denied or left out before. */
	public List<EventsDraft.Event> unwanted(UUID userId, Collection<String> messageIds) {
		return messageIds.isEmpty() ? List.of() : changes.findUnwanted(userId, messageIds)
			.stream()
			.flatMap(change -> values(change).map(values -> new EventsDraft.Event(change.getSourceMessageId(), values)).stream())
			.toList();
	}

	private static boolean canBeApproved(Approval approval) {
		return approval.getState() == State.WAITING && !isOver(approval);
	}

	/** The cards that were approved, but have no result yet. */
	List<Card> sending(UUID conversationId) {
		return open(conversationId).filter(approval -> approval.getState() == State.SENDING).map(this::card).toList();
	}

	private Stream<Approval> open(UUID conversationId) {
		return (conversationId == null) ? Stream.empty() : approvals.findOpenOf(conversationId).stream();
	}

	/** Ends the cards of a conversation whose time is over. No timer is needed, because this runs whenever they are read. */
	@Transactional
	public void expire(UUID conversationId) {
		open(conversationId).filter(ApprovalService::isOver)
			.toList()
			.forEach(approval -> finish(approval.getId(), State.WAITING, State.EXPIRED));
	}

	/**
	 * The user approved exactly this content.
	 * @return false when another decision was faster or the time is over; then nothing may be sent
	 */
	@Transactional
	boolean approve(Card card, String subject, String text) {
		Draft shown = card.email();
		Draft approved = new Draft(shown.messageId(), shown.threadId(), shown.recipient(), shown.recipientName(), subject, text);
		Approval before = approvals.findById(card.id()).orElseThrow();
		if (approvals.approve(card.id(), fingerprint(before.getUserId(), card.runId(), approved), Instant.now()) == 0) {
			if (isOver(before)) {
				finish(card.id(), State.WAITING, State.EXPIRED);
			}
			return false;
		}
		// Gone when Google was disconnected a moment ago
		if (emails.setContent(card.id(), subject, cipher.encrypt(text)) == 0) {
			finish(card.id(), State.SENDING, State.CANCELLED);
			return false;
		}
		audit.card(card.runId(), card.action().name(), State.SENDING.name(), Decision.ALLOW, Map.of("text_length", text.length(),
				"edited", !text.equals(shown.text()) || !subject.equals(shown.subject())));
		return true;
	}

	/**
	 * The user approved these events of the card with exactly these values, which have been checked. The others lose their
	 * tick.
	 * @return false when another decision was faster or the time is over; then nothing may be created
	 */
	@Transactional
	boolean approve(Card card, Map<Integer, EventValues> ticked) {
		Approval before = approvals.findById(card.id()).orElseThrow();
		Map<Integer, String> fingerprints = new LinkedHashMap<>();
		int edited = 0;
		for (Card.Event event : card.events()) {
			EventValues values = ticked.get(event.position());
			fingerprints.put(event.position(), fingerprint(before.getUserId(), card.runId(), event.position(), event.messageId(),
					event.moved(), (values != null) ? values : event.values()));
			edited += (values != null && !values.equals(event.values())) ? 1 : 0;
		}
		List<String> approved = fingerprints.entrySet()
			.stream()
			.filter(entry -> ticked.containsKey(entry.getKey()))
			.map(Map.Entry::getValue)
			.toList();
		if (approvals.approve(card.id(), Fingerprint.ofCard(before.getUserId(), card.runId(), approved), Instant.now()) == 0) {
			if (isOver(before)) {
				finish(card.id(), State.WAITING, State.EXPIRED);
			}
			return false;
		}
		for (Card.Event event : card.events()) {
			EventValues values = ticked.getOrDefault(event.position(), event.values());
			// Gone when Google was disconnected a moment ago
			if (changes.setApproved(new CalendarChange.Key(card.id(), event.position()), cipher.encrypt(values.toJson()),
					fingerprints.get(event.position()), ticked.containsKey(event.position())) == 0) {
				finish(card.id(), State.SENDING, State.CANCELLED);
				return false;
			}
		}
		audit.card(card.runId(), card.action().name(), State.SENDING.name(), Decision.ALLOW,
				Map.of("proposed", card.events().size(), "ticked", ticked.size(), "edited", edited));
		return true;
	}

	/** Saved before the request goes out. */
	void started(UUID id, int position) {
		changes.change(new CalendarChange.Key(id, position), CalendarChange.State.PROPOSED, CalendarChange.State.STARTED, null);
	}

	/** What became of one event. {@code reason} is null unless it was certainly not created. */
	void ended(UUID id, int position, CalendarChange.State state, Reason reason) {
		CalendarChange.Key key = new CalendarChange.Key(id, position);
		if (changes.change(key, CalendarChange.State.STARTED, state, reason) == 0) {
			changes.change(key, CalendarChange.State.PROPOSED, state, reason);
		}
	}

	/** Every ticked event has its result, so the card gets one too. */
	@Transactional
	void ended(UUID id) {
		List<CalendarChange.State> results = changes.findByKeyApprovalIdOrderByKeyPosition(id)
			.stream()
			.filter(CalendarChange::isTicked)
			.map(CalendarChange::getState)
			.toList();
		boolean certain = results.stream()
			.allMatch(state -> state == CalendarChange.State.DONE || state == CalendarChange.State.NOT_DONE);
		// Without rows Google was disconnected meanwhile, and nobody can tell any more
		finish(id, State.SENDING, (results.isEmpty() || !certain) ? State.UNKNOWN
				: results.contains(CalendarChange.State.DONE) ? State.SENT : State.FAILED);
	}

	/** A card that was decided before stays as it is. Empty when the user has no such card. */
	@Transactional
	public Optional<Card> deny(UUID userId, UUID id) {
		return approvals.findByIdAndUserId(id, userId).map(approval -> {
			finish(id, State.WAITING, isOver(approval) ? State.EXPIRED : State.DENIED);
			return card(approvals.findById(id).orElseThrow());
		});
	}

	/** Gmail has the email. */
	@Transactional
	void sent(UUID id, String gmailMessageId) {
		emails.setSent(id, gmailMessageId, Instant.now());
		finish(id, State.SENDING, State.SENT);
	}

	/** Certainly not sent. */
	@Transactional
	void failed(UUID id) {
		finish(id, State.SENDING, State.FAILED);
	}

	@Transactional
	void unknown(UUID id) {
		finish(id, State.SENDING, State.UNKNOWN);
	}

	/** Google was disconnected: no card can be approved any more, and no content stays. */
	@Transactional
	public void forget(UUID userId) {
		approvals.findByUserIdAndState(userId, State.WAITING)
			.forEach(approval -> finish(approval.getId(), State.WAITING, State.CANCELLED));
		emails.deleteAllOf(userId);
		changes.deleteAllOf(userId);
	}

	/** Does nothing when the card is no longer in the state {@code from}. */
	private void finish(UUID id, State from, State to) {
		// Read before the change, because the text can be gone after it
		Approval approval = approvals.findById(id).orElseThrow();
		if (approvals.change(id, from, to, Instant.now()) == 0) {
			return;
		}
		boolean events = approval.getAction() == Action.CHANGE_CALENDAR;
		List<Card.Event> ticked = events ? events(id).stream().filter(Card.Event::ticked).toList() : List.of();
		End end = events ? endOfEvents(to, ticked, approval.isFromBrief())
				: end(to, approval.getAction(), emails.findById(id).map(OutgoingEmail::getRecipient).orElse(null));
		Run run = runs.findById(approval.getRunId()).orElseThrow();
		if (approval.isFromBrief()) {
			// The brief itself is there, whatever became of the events
			boolean partial = end.status() != Status.COMPLETED || approval.isSourceMissing();
			run.decidedBelow(partial ? Status.PARTIAL : Status.COMPLETED, end.stopReason(), end.reply());
		}
		else {
			run.decided(end.status(), end.stopReason(), end.reply());
		}
		runs.save(run);
		audit.card(approval.getRunId(), approval.getAction().name(), to.name(), (to == State.DENIED) ? Decision.DENY : null,
				(to == State.SENT || to == State.FAILED || to == State.UNKNOWN) ? results(ticked) : Map.of());
	}

	/** Numbers and fixed words only. */
	private static Map<String, Object> results(List<Card.Event> ticked) {
		if (ticked.isEmpty()) {
			return Map.of();
		}
		return Map.of("done", ticked.stream().filter(event -> event.state() == CalendarChange.State.DONE).count(), "reasons",
				ticked.stream().filter(event -> event.reason() != null).map(event -> event.reason().name()).sorted().toList());
	}

	private static End endOfEvents(State state, List<Card.Event> ticked, boolean fromBrief) {
		String done = titles(ticked, CalendarChange.State.DONE);
		boolean moves = ticked.stream().anyMatch(Card.Event::isMove);
		String notDone = titles(ticked, CalendarChange.State.NOT_DONE);
		String unknown = titles(ticked, CalendarChange.State.UNKNOWN);
		return switch (state) {
			case SENT -> new End(notDone.isEmpty() ? Status.COMPLETED : Status.PARTIAL,
					notDone.isEmpty() ? "CALENDAR_CHANGED" : "CALENDAR_PARTLY_CHANGED",
					(moves ? "I changed your calendar: " : "I added this to your calendar: ") + done + "."
							+ (notDone.isEmpty() ? "" : (moves ? " Not done: " : " I did not add this: ") + notDone + ". The card says why."));
			case FAILED -> new End(Status.FAILED, "CALENDAR_NOT_CHANGED",
					(moves ? "I changed nothing in your calendar." : "I added nothing to your calendar.") + " The card says why.");
			case UNKNOWN -> new End(Status.PARTIAL, "CALENDAR_UNKNOWN",
					"I could not find out whether " + (unknown.isEmpty() ? "the events were" : "this was")
							+ (moves ? " changed in your calendar" : " added to your calendar")
							+ (unknown.isEmpty() ? "" : ": " + unknown) + ". Please look there before you try again."
							+ (done.isEmpty() ? "" : (moves ? " Done: " : " I added this: ") + done + "."));
			case DENIED -> new End(Status.COMPLETED, "APPROVAL_DENIED", "You denied the card, so your calendar was not changed.");
			case EXPIRED -> new End(Status.COMPLETED, "APPROVAL_EXPIRED",
					"The time to approve the events was over, so your calendar was not changed. You can ask me again.");
			case REPLACED -> new End(Status.COMPLETED, "APPROVAL_REPLACED",
					(fromBrief ? "A newer brief" : "A corrected card")
							+ " took the place of this card, so your calendar was not changed.");
			case CANCELLED -> new End(Status.COMPLETED, "APPROVAL_CANCELLED",
					"Google was disconnected, so your calendar was not changed.");
			case WAITING, SENDING -> throw new IllegalArgumentException("Not an end: " + state);
		};
	}

	private static String titles(List<Card.Event> events, CalendarChange.State state) {
		return events.stream()
			.filter(event -> event.state() == state)
			.map(event -> '"' + event.values().title() + "\" (" + (event.isMove() ? "new time " : "") + DAY.format(event.values().start())
					+ ")")
			.collect(Collectors.joining(", "));
	}

	/** {@code recipient} is null when Google was disconnected meanwhile. */
	private static End end(State state, Action action, String recipient) {
		String email = (action == Action.SEND_REPLY) ? "reply" : "email";
		return switch (state) {
			case SENT -> new End(Status.COMPLETED, "EMAIL_SENT", "I sent the " + email + ((recipient != null) ? " to " + recipient : "") + ".");
			case FAILED -> new End(Status.FAILED, "EMAIL_NOT_SENT",
					"The " + email + " was not sent, because Gmail did not accept it. You can ask me to write it again.");
			case UNKNOWN -> new End(Status.PARTIAL, "EMAIL_UNKNOWN", "I could not find out whether the " + email
					+ " was sent. Please look in the Sent folder of Gmail before you try again.");
			case DENIED -> new End(Status.COMPLETED, "APPROVAL_DENIED", "You denied the " + email + ", so it was not sent.");
			case EXPIRED -> new End(Status.COMPLETED, "APPROVAL_EXPIRED",
					"The time to approve the " + email + " was over, so it was not sent. You can ask me to write it again.");
			case REPLACED -> new End(Status.COMPLETED, "APPROVAL_REPLACED",
					"A newer card took the place of this " + email + ", so it was not sent.");
			case CANCELLED -> new End(Status.COMPLETED, "APPROVAL_CANCELLED",
					"Google was disconnected, so the " + email + " was not sent.");
			case WAITING, SENDING -> throw new IllegalArgumentException("Not an end: " + state);
		};
	}

	private Card card(Approval approval) {
		return (approval.getAction() == Action.CHANGE_CALENDAR) ? Card.of(approval, null, events(approval.getId()))
				: Card.of(approval, emails.findById(approval.getId()).map(this::draft).orElse(null), List.of());
	}

	/** Empty when the key was changed: such a card cannot be approved. */
	private List<Card.Event> events(UUID id) {
		List<CalendarChange> rows = changes.findByKeyApprovalIdOrderByKeyPosition(id);
		List<Card.Event> events = rows.stream()
			.flatMap(row -> values(row).map(values -> new Card.Event(row.getKey().position(), row.getSourceMessageId(), values,
					moved(row), row.isTicked(), row.getState(), row.getReason())).stream())
			.toList();
		return (events.size() == rows.size()) ? events : List.of();
	}

	private static Moved moved(CalendarChange change) {
		return (change.getEventId() != null) ? new Moved(change.getEventId(), change.getEventVersion()) : null;
	}

	private Optional<EventValues> values(CalendarChange change) {
		try {
			return Optional.of(EventValues.ofJson(cipher.decrypt(change.getEncryptedValues())));
		}
		catch (RuntimeException ex) {
			return Optional.empty();
		}
	}

	/** Null when the key was changed: such a card cannot be approved. */
	private Draft draft(OutgoingEmail email) {
		try {
			return new Draft(email.getReplyToMessageId(), email.getThreadId(), email.getRecipient(), email.getRecipientName(),
					email.getSubject(), cipher.decrypt(email.getEncryptedText()));
		}
		catch (RuntimeException ex) {
			return null;
		}
	}

	/** Whether this text can be sent. */
	public static boolean isText(String text) {
		return text != null && !text.isBlank() && text.length() <= MAX_TEXT && text.indexOf('\0') < 0;
	}

	/** Whether a new email can have this subject. */
	public static boolean isSubject(String subject) {
		return subject != null && !subject.isBlank() && subject.length() <= MAX_SUBJECT
				&& subject.chars().noneMatch(sign -> Character.isISOControl(sign) || sign == '\u2028' || sign == '\u2029');
	}

	private static boolean isOver(Approval approval) {
		return approval.getState() == State.WAITING && !approval.getExpiresAt().isAfter(Instant.now());
	}

	private static String fingerprint(UUID userId, UUID runId, Draft draft) {
		return Fingerprint.of(userId, runId, tool(draft.action()), draft.messageId(), draft.recipient(), draft.subject(),
				draft.text());
	}

	private static String fingerprint(UUID userId, UUID runId, int position, String messageId, Moved moved, EventValues values) {
		if (moved != null) {
			return Fingerprint.ofMove(userId, runId, position, messageId, moved.eventId(), moved.version(), values.start().toString(),
					values.end().toString(), values.zone());
		}
		return Fingerprint.ofEvent(userId, runId, ToolDefinitions.CALENDAR_CREATE, position, messageId, values.title(),
				values.start().toString(), values.end().toString(), values.zone(), values.location(), values.description());
	}

	static String tool(Action action) {
		return switch (action) {
			case SEND_REPLY -> ToolDefinitions.GMAIL_SEND_REPLY;
			case SEND_NEW_EMAIL -> ToolDefinitions.GMAIL_SEND_NEW;
			case CHANGE_CALENDAR -> ToolDefinitions.CALENDAR_CREATE;
		};
	}

}
