package com.claudeduet.workflows;

import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.Draft;
import com.claudeduet.common.UserClock;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.workflows.NewEmailWriter.Written;
import com.claudeduet.workflows.TypedAddresses.Selection;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Writes a new email to an address that the user typed and hands it over for a card. It cannot send. It gets only messages of
 * the user, never an email, an event or an answer of the app, so that none of them can get into the text. Contract:
 * specs/005-approval-send-reply/contracts/email-writing.md
 */
@Component
public class NewEmailWorkflow {

	/** The email of these cards never left, so "write it again" can mean it. */
	private static final List<State> NOT_SENT = List.of(State.DENIED, State.EXPIRED, State.FAILED, State.CANCELLED);

	private final NewEmailWriter writer;

	private final TypedAddresses addresses;

	private final ApprovalService approvals;

	private final GoogleConnectionService connections;

	private final RunRepository runs;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	NewEmailWorkflow(NewEmailWriter writer, TypedAddresses addresses, ApprovalService approvals,
			GoogleConnectionService connections, RunRepository runs, ModelCallRecorder recorder, AuditTrail audit,
			@Value("${app.time-zone}") String zone) {
		this.writer = writer;
		this.addresses = addresses;
		this.approvals = approvals;
		this.connections = connections;
		this.runs = runs;
		this.recorder = recorder;
		this.audit = audit;
		this.clock = UserClock.of(zone);
	}

	/**
	 * {@code continues} is whether the message belongs to the conversation before it. Otherwise it stands alone.
	 * @throws ModelException when the model gives no answer or a limit of the run is reached
	 */
	public Outcome run(Run run, boolean continues, RunBudget budget) {
		if (connections.findUsable(run.getUserId(), GoogleConnectionService.GMAIL_SEND_SCOPE).isEmpty()) {
			return ReplyWorkflow.sendingNotAllowed();
		}
		// The card of a reply can hold words of an email, so it never counts here
		Card card = approvals.waiting(run.getConversationId())
			.filter(waiting -> waiting.action() == Action.SEND_NEW_EMAIL && waiting.email() != null)
			.orElse(null);
		Draft current = (continues && card != null) ? card.email() : null;
		List<String> messages = messages(run, continues, current != null);

		long start = System.nanoTime();
		Written written = writer.write(
				Map.of("now", UserClock.describe(budget.now(clock).truncatedTo(ChronoUnit.SECONDS), clock.getZone()), "card",
						(card != null) ? "waiting" : NewEmailWriter.NONE, "current_subject",
						(current != null) ? current.subject() : NewEmailWriter.NONE, "current_text",
						(current != null) ? current.text() : NewEmailWriter.NONE, "earlier_messages", earlier(messages), "request",
						run.getRequest()),
				card != null, recorder.forRun(run.getId()), budget).orElse(null);
		audit.stage(run.getId(), "WRITE_EMAIL", (written != null) ? written.action().name() : "FAILED", null, Map.of(),
				Duration.ofNanos(System.nanoTime() - start));
		if (written == null) {
			return new Outcome(Status.FAILED, Outcome.STAGE_FAILED, "I could not write this email. Please try again.");
		}
		Selection to = addresses.select(run, messages, written.person(), (current != null) ? current.recipient() : null);
		return switch (written.action()) {
			case ASK_WHAT -> question((to.address() != null) ? "What should the email to " + to.address() + " say?"
					: "What should the email say? " + askForAddress(to));
			case USE_CARD -> new Outcome(Status.COMPLETED, Outcome.USE_CARD,
					"Nothing was sent yet. Please check the card and press Approve and send there.");
			case NEEDS_MAILBOX -> notPossible("I cannot put content of your emails or your calendar into a new email yet. Tell me in"
					+ " your own words what it should say, or type it on the card.");
			case NOT_POSSIBLE -> notPossible("I can only send one plain text email to one address, right after you approve it."
					+ " Several recipients, copies, attachments and a later time are not possible.");
			case WRITE -> (to.address() == null) ? question(askForAddress(to))
					: new Outcome(Status.WAITING_APPROVAL, Outcome.APPROVAL_REQUIRED,
							"I wrote a new email to " + to.address()
									+ ". Please check it. It is sent only when you press Approve and send.",
							List.of(), List.of(), new Draft(null, null, to.address(), null, written.subject(), written.text()));
		};
	}

	/**
	 * What the user wrote for this email, newest first: this message, those before it that it answers, and the request of an
	 * email that was not sent. A waiting card already holds what was said before it.
	 */
	private List<String> messages(Run run, boolean continues, boolean cardWaits) {
		List<String> messages = new ArrayList<>(List.of(run.getRequest()));
		if (!continues || run.getConversationId() == null) {
			return messages;
		}
		List<Run> before = runs.findTop50ByConversationIdAndRequestIsNotNullAndStatusIsNotNullOrderByStartedAtDesc(run.getConversationId())
			.stream()
			.filter(earlier -> !earlier.getId().equals(run.getId()))
			.toList();
		Map<UUID, Card> cards = approvals.ofRuns(before.stream().map(Run::getId).toList());
		boolean emailFound = cardWaits;
		for (Run earlier : before) {
			Card card = cards.get(earlier.getId());
			boolean notSent = !emailFound && card != null && card.action() == Action.SEND_NEW_EMAIL
					&& NOT_SENT.contains(card.state());
			if (!notSent && !TypedAddresses.isQuestion(earlier)) {
				break;
			}
			emailFound |= notSent;
			messages.add(earlier.getRequest());
		}
		return messages;
	}

	/** Oldest first, one entry for each message. */
	private static String earlier(List<String> messages) {
		if (messages.size() == 1) {
			return NewEmailWriter.NONE;
		}
		return String.join("\n", messages.subList(1, messages.size())
			.reversed()
			.stream()
			.map(message -> "- " + message.strip().replaceAll("\\R", "\n  "))
			.toList());
	}

	private static String askForAddress(Selection to) {
		return to.several() ? "Which one address should I write to? Please type it in full."
				: "Please type the full email address that I should write to. I never take one from an email or guess it.";
	}

	private static Outcome question(String text) {
		return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, text);
	}

	private static Outcome notPossible(String reason) {
		return new Outcome(Status.COMPLETED, Outcome.EMAIL_NOT_POSSIBLE, reason);
	}

}
