package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.persistence.Approval;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.ApprovalRepository;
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
 * counts. The run of a card gets the result as its reply. Nothing is sent here; {@link EmailSender} does that.
 */
@Service
public class ApprovalService {

	public static final int MAX_TEXT = 2000;

	/** For a new email. A reply keeps the subject of the answered one. */
	public static final int MAX_SUBJECT = 200;

	/** How a run ends with this state, and what the user reads. */
	private record End(Status status, String stopReason, String reply) {
	}

	private final ApprovalRepository approvals;

	private final OutgoingEmailRepository emails;

	private final RunRepository runs;

	private final TokenCipher cipher;

	private final AuditTrail audit;

	private final Duration validFor;

	ApprovalService(ApprovalRepository approvals, OutgoingEmailRepository emails, RunRepository runs, TokenCipher cipher,
			AuditTrail audit, @Value("${app.approval.valid-for}") Duration validFor) {
		this.approvals = approvals;
		this.emails = emails;
		this.runs = runs;
		this.cipher = cipher;
		this.audit = audit;
		this.validFor = validFor;
	}

	/** The run ends in the same transaction. An older card of the conversation that still waits is replaced. */
	@Transactional
	public Card save(Run run, Draft draft) {
		if (run.getConversationId() != null) {
			for (Approval older : approvals.findOpenOf(run.getConversationId())) {
				finish(older.getId(), State.WAITING, isOver(older) ? State.EXPIRED : State.REPLACED);
			}
		}
		Instant now = Instant.now();
		Approval approval = approvals.save(new Approval(run.getId(), run.getUserId(), draft.action(),
				fingerprint(run.getUserId(), run.getId(), draft), now, now.plus(validFor)));
		emails.save(new OutgoingEmail(approval.getId(), draft.messageId(), draft.threadId(), draft.recipient(),
				draft.recipientName(), draft.subject(), cipher.encrypt(draft.text())));
		audit.card(run.getId(), draft.action().name(), State.WAITING.name(), Decision.ASK,
				Map.of("text_length", draft.text().length()));
		return Card.of(approval, draft);
	}

	public Optional<Card> find(UUID userId, UUID id) {
		return approvals.findByIdAndUserId(id, userId).map(this::card);
	}

	/** By run. The caller has checked that the runs belong to the user. */
	public Map<UUID, Card> ofRuns(Collection<UUID> runIds) {
		return approvals.findByRunIdIn(runIds).stream().map(this::card).collect(Collectors.toMap(Card::runId, Function.identity()));
	}

	/** The card of the conversation that can be approved right now. {@code conversationId} can be null. */
	public Optional<Card> waiting(UUID conversationId) {
		return open(conversationId).filter(approval -> approval.getState() == State.WAITING && !isOver(approval))
			.map(this::card)
			.findFirst();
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
	}

	/** Does nothing when the card is no longer in the state {@code from}. */
	private void finish(UUID id, State from, State to) {
		// Read before the change, because the text can be gone after it
		Approval approval = approvals.findById(id).orElseThrow();
		if (approvals.change(id, from, to, Instant.now()) == 0) {
			return;
		}
		End end = end(to, approval.getAction(), emails.findById(id).map(OutgoingEmail::getRecipient).orElse(null));
		Run run = runs.findById(approval.getRunId()).orElseThrow();
		run.decided(end.status(), end.stopReason(), end.reply());
		runs.save(run);
		audit.card(approval.getRunId(), approval.getAction().name(), to.name(), (to == State.DENIED) ? Decision.DENY : null,
				Map.of());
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
		return Card.of(approval, emails.findById(approval.getId()).map(this::draft).orElse(null));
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

	static String tool(Action action) {
		return switch (action) {
			case SEND_REPLY -> ToolDefinitions.GMAIL_SEND_REPLY;
			case SEND_NEW_EMAIL -> ToolDefinitions.GMAIL_SEND_NEW;
		};
	}

}
