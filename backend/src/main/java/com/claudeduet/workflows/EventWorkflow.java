package com.claudeduet.workflows;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.EventsDraft;
import com.claudeduet.approval.SameMeeting;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.workflows.EmailTarget.Opened;
import com.claudeduet.workflows.EmailTarget.Target;
import com.claudeduet.workflows.EmailTarget.Wording;
import com.claudeduet.workflows.MeetingProposals.Kind;
import com.claudeduet.workflows.MeetingProposals.Proposals;
import com.claudeduet.workflows.MeetingReader.Asked;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import org.springframework.stereotype.Component;

/**
 * Prepares a calendar event, or a new time for one, from one email that the user named, and hands it over for a card. It
 * cannot create or move one.
 * Contract: specs/005-approval-send-reply/contracts/meeting-reading.md
 */
@Component
public class EventWorkflow {

	private static final String LABEL = "E1";

	private static final Wording WORDING = new Wording(
			"Find the email with the meeting that this message wants to put in the calendar. The day of the meeting is not the day"
					+ " on which the email was sent, so never use it as the period.",
			"Which email has the meeting?", "I prepared no event", true);

	/** {@code found} is whether an email with a meeting fits, or several emails do. */
	private record Attempt(Outcome outcome, boolean found) {
	}

	private final EmailTarget target;

	private final MeetingReader reader;

	private final MeetingProposals proposals;

	private final ApprovalService approvals;

	private final GoogleConnectionService connections;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	EventWorkflow(EmailTarget target, MeetingReader reader, MeetingProposals proposals, ApprovalService approvals,
			GoogleConnectionService connections, ModelCallRecorder recorder, AuditTrail audit) {
		this.target = target;
		this.reader = reader;
		this.proposals = proposals;
		this.approvals = approvals;
		this.connections = connections;
		this.recorder = recorder;
		this.audit = audit;
	}

	/**
	 * {@code before} is the conversation that the request belongs to, and {@code named} what it refers to there.
	 * @throws com.claudeduet.llm.ModelException when the model gives no answer or a limit of the run is reached
	 */
	public Outcome run(Run run, ConversationContext before, List<KnownItem> named, RunBudget budget) {
		if (connections.findUsable(run.getUserId(), GoogleConnectionService.CALENDAR_WRITE_SCOPE).isEmpty()) {
			return creatingNotAllowed();
		}
		List<EventsDraft.Event> waiting = approvals.waitingEvents(run.getConversationId());
		if (!waiting.isEmpty() && named.isEmpty() && before != ConversationContext.NEW) {
			return useCard(List.of());
		}
		return prepare(run, before, named, waiting, budget).outcome();
	}

	/**
	 * For an event that the user described without a day and a time: an email can say more. Empty when no email with a
	 * meeting fits, or the mailbox cannot be read.
	 * @throws com.claudeduet.llm.ModelException when the model gives no answer or a limit of the run is reached
	 */
	Optional<Outcome> search(Run run, RunBudget budget) {
		Attempt attempt = prepare(run, ConversationContext.NEW, List.of(), approvals.waitingEvents(run.getConversationId()), budget);
		return attempt.found() ? Optional.of(attempt.outcome()) : Optional.empty();
	}

	private Attempt prepare(Run run, ConversationContext before, List<KnownItem> named, List<EventsDraft.Event> waiting,
			RunBudget budget) {
		Target email = target.find(run, before, named, null, WORDING, budget);
		if (email.end() != null) {
			return new Attempt(email.end(), Outcome.HANDED_OVER.equals(email.end().stopReason()));
		}
		Opened opened = target.open(run, email.messageId(), WORDING, budget);
		if (opened.end() != null) {
			return new Attempt(opened.end(), false);
		}

		Instant now = target.now(budget);
		Evidence source = opened.evidence().getFirst();
		long start = System.nanoTime();
		// Which event is moved is found by code. The model could take the old time in this answer for the new one.
		boolean which = EventText.asksWhich(question(before));
		List<Found> found = reader.read(
				List.of(new Source(LABEL, email.messageId(), source.getSender(), source.getSubject(), source.getSentAt(), opened.text())),
				which ? Asked.NOTHING : new Asked(question(before), run.getRequest()), now, target.zone(), recorder.forRun(run.getId()), budget)
			.orElse(null);
		audit.stage(run.getId(), "READ_MEETINGS", (found != null) ? "DONE" : "FAILED", null,
				Map.of("meetings", (found != null) ? found.size() : 0), Duration.ofNanos(System.nanoTime() - start));
		if (found == null) {
			return new Attempt(new Outcome(Status.FAILED, Outcome.STAGE_FAILED, "I could not prepare the event. Please try again.",
					opened.evidence()), true);
		}
		if (found.isEmpty()) {
			return new Attempt(new Outcome(Status.COMPLETED, Outcome.NO_EVENT,
					"I found no meeting in this email that I can put in your calendar.", opened.evidence()), false);
		}
		return new Attempt(outcome(proposals.prepare(run.getId(), run.getUserId(), found, false,
				which ? run.getRequest() : null, now, budget), waiting,
				opened.evidence()), true);
	}

	static Outcome creatingNotAllowed() {
		return new Outcome(Status.FAILED, Outcome.CREATING_NOT_ALLOWED, "I am not allowed to create calendar events yet, so I"
				+ " prepared nothing. Open the start page, connect Google again and allow it. Then ask me once more.");
	}

	private static String question(ConversationContext before) {
		return (before.lastReply() == LastReply.QUESTION) ? before.exchanges().getLast().reply() : MeetingReader.NONE;
	}

	private static Outcome outcome(Proposals prepared, List<EventsDraft.Event> waiting, List<Evidence> evidence) {
		List<EventsDraft.Event> events = prepared.events().stream().filter(event -> !isOn(waiting, event)).toList();
		String others = prepared.notes().stream().map(EventText.ENGLISH::line).collect(Collectors.joining("\n"));
		if (!events.isEmpty()) {
			return new Outcome(Status.WAITING_APPROVAL, Outcome.APPROVAL_REQUIRED, lines(
					"I prepared " + what(events) + " from this email. Please check the card. "
							+ (hasMove(events) ? "Nothing changes before you approve it there."
									: "Nothing is created before you press Approve and create."), others),
					evidence, List.of(), new EventsDraft(false, false, events));
		}
		if (!prepared.events().isEmpty()) {
			return useCard(evidence);
		}
		if (prepared.has(Kind.UNCLEAR) || prepared.has(Kind.SEVERAL)) {
			return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, others, evidence);
		}
		return prepared.has(Kind.CALENDAR_UNREADABLE) ? new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED, others, evidence)
				: new Outcome(Status.COMPLETED, Outcome.NO_EVENT, others, evidence);
	}

	private static String what(List<EventsDraft.Event> events) {
		if (events.size() > 1) {
			return events.size() + (hasMove(events) ? " changes" : " events");
		}
		return hasMove(events) ? "a new time for an event of your calendar" : "an event";
	}

	private static boolean hasMove(List<EventsDraft.Event> events) {
		return events.stream().anyMatch(event -> event.moved() != null);
	}

	private static Outcome useCard(List<Evidence> evidence) {
		return new Outcome(Status.COMPLETED, Outcome.USE_CARD, "Nothing was changed yet. Please check the card, change it there if"
				+ " something is wrong, and press Approve and create, or Approve and move. For another meeting, name its email.", evidence);
	}

	/** "Yes, create it" while a card waits must not lead to a second card for the same meeting. */
	private static boolean isOn(List<EventsDraft.Event> waiting, EventsDraft.Event event) {
		return waiting.stream()
			.anyMatch(other -> other.messageId().equals(event.messageId())
					&& (SameMeeting.sameTitle(other.values().title(), event.values().title())
							|| other.values().start().equals(event.values().start())));
	}

	private static String lines(String... lines) {
		return Stream.of(lines).filter(line -> !line.isEmpty()).collect(Collectors.joining("\n\n"));
	}

}
