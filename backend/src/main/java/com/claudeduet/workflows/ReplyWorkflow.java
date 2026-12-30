package com.claudeduet.workflows;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.Draft;
import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.gmail.KeptEmails.Email;
import com.claudeduet.connectors.gmail.OutgoingMessage;
import com.claudeduet.connectors.gmail.OutgoingMessage.Address;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.workflows.EmailTarget.Opened;
import com.claudeduet.workflows.EmailTarget.Target;
import com.claudeduet.workflows.EmailTarget.Wording;
import com.claudeduet.workflows.ReplyWriter.Written;
import org.springframework.stereotype.Component;

/**
 * Writes a reply to one email and hands it over for a card. It cannot send. Recipient and subject come from the opened
 * email, never from a model. Contract: specs/005-approval-send-reply/contracts/reply-writing.md
 */
@Component
public class ReplyWorkflow {

	private static final int MAX_NAME = 200;

	private static final int MAX_SUBJECT = 500;

	private static final Wording WORDING = new Wording(
			"Find the email that this message wants to answer. Never search for words of the answer.", "Which email should I answer?",
			"I wrote no reply", false);

	private final EmailTarget target;

	private final ReplyWriter writer;

	private final ApprovalService approvals;

	private final GoogleConnectionService connections;

	private final AppUserRepository users;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	ReplyWorkflow(EmailTarget target, ReplyWriter writer, ApprovalService approvals, GoogleConnectionService connections,
			AppUserRepository users, ModelCallRecorder recorder, AuditTrail audit) {
		this.target = target;
		this.writer = writer;
		this.approvals = approvals;
		this.connections = connections;
		this.users = users;
		this.recorder = recorder;
		this.audit = audit;
	}

	/**
	 * {@code before} is the conversation that the request belongs to, and {@code named} what it refers to there.
	 * @throws ModelException when the model gives no answer or a limit of the run is reached
	 */
	public Outcome run(Run run, ConversationContext before, List<KnownItem> named, RunBudget budget) {
		if (connections.findUsable(run.getUserId(), GoogleConnectionService.GMAIL_SEND_SCOPE).isEmpty()) {
			return sendingNotAllowed();
		}
		Card card = approvals.waiting(run.getConversationId()).orElse(null);
		boolean ofReply = card != null && card.action() == Action.SEND_REPLY && card.email() != null;
		Target answered = target.find(run, before, named, ofReply ? card.email().messageId() : null, WORDING, budget);
		if (answered.end() != null) {
			return answered.end();
		}
		Opened opened = target.open(run, answered.messageId(), WORDING, budget);
		if (opened.end() != null) {
			return opened.end();
		}
		List<Evidence> evidence = opened.evidence();
		Email email = opened.email();
		Address sender = (email != null) ? OutgoingMessage.address(email.sender()).orElse(null) : null;
		if (sender == null) {
			return notPossible("I cannot answer this email, because it has no sender address that I can write to.", evidence);
		}
		if (users.findById(run.getUserId()).map(AppUser::getEmail).filter(sender.address()::equalsIgnoreCase).isPresent()) {
			return notPossible("You wrote this email yourself. I can only answer an email from somebody else.", evidence);
		}

		boolean changesCard = ofReply && card.email().messageId().equals(answered.messageId());
		long start = System.nanoTime();
		Written written = writer.write(
				Map.of("now", UserClock.describe(target.now(budget), target.zone()), "card", (card != null) ? "waiting" : ReplyWriter.NONE,
						"sender", email.sender(), "subject", (email.subject() != null) ? email.subject() : ReplyWriter.NONE, "date",
						(email.receivedAt() != null) ? UserClock.describe(email.receivedAt(), target.zone()) : ReplyWriter.NONE,
						"email", opened.text(), "earlier_messages",
						before.messages(), "current_text", changesCard ? card.email().text() : ReplyWriter.NONE, "request",
						run.getRequest()),
				card != null, recorder.forRun(run.getId()), budget).orElse(null);
		audit.stage(run.getId(), "WRITE_REPLY", (written != null) ? written.action().name() : "FAILED", null, Map.of(),
				Duration.ofNanos(System.nanoTime() - start));
		if (written == null) {
			return new Outcome(Status.FAILED, Outcome.STAGE_FAILED, "I could not write a reply. Please try again.", evidence);
		}
		String who = sender.name().isEmpty() ? sender.address() : sender.name();
		return switch (written.action()) {
			case ASK_WHAT -> new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, "What should the reply to " + who + " say?", evidence);
			case USE_CARD -> new Outcome(Status.COMPLETED, Outcome.USE_CARD,
					"Nothing was sent yet. Please check the card and press Approve and send there.", evidence);
			case NOT_POSSIBLE -> notPossible("I can only send one plain text reply, right after you approve it, to the person who"
					+ " wrote the email. Other recipients, copies, attachments and a later time are not possible.", evidence);
			case WRITE -> new Outcome(Status.WAITING_APPROVAL, Outcome.APPROVAL_REQUIRED,
					"I wrote a reply to " + who + ". Please check it. It is sent only when you press Approve and send.", evidence,
					List.of(), new Draft(answered.messageId(), email.threadId(), sender.address(), name(sender), subject(email.subject()),
							written.text()));
		};
	}

	static Outcome sendingNotAllowed() {
		return new Outcome(Status.FAILED, Outcome.SENDING_NOT_ALLOWED, "I am not allowed to send email yet, so I wrote nothing."
				+ " Open the start page, connect Google again and allow sending. Then ask me once more.");
	}

	private static Outcome notPossible(String reason, List<Evidence> evidence) {
		return new Outcome(Status.COMPLETED, Outcome.EMAIL_NOT_POSSIBLE, reason, evidence);
	}

	private static String name(Address sender) {
		return sender.name().isEmpty() ? null : sender.name().substring(0, Math.min(MAX_NAME, sender.name().length()));
	}

	static String subject(String answered) {
		String subject = (answered != null) ? answered.replaceAll("\\p{Cntrl}+", " ").strip() : "";
		if (subject.isEmpty()) {
			return "Re: (no subject)";
		}
		String reply = subject.regionMatches(true, 0, "Re:", 0, 3) ? subject : "Re: " + subject;
		return reply.substring(0, Math.min(MAX_SUBJECT, reply.length()));
	}

}
