package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.workflows.TypedAddresses;
import org.springframework.stereotype.Service;

/**
 * Sends an approved email once and finds out what became of it. It never sends again: after an unclear answer it looks
 * for the mark of the email in the Sent folder. See specs/005-approval-send-reply/research.md, R5 and R6.
 */
@Service
public class EmailSender {

	/** After this time no sending of an earlier process can still be running. */
	private static final Duration LONGEST = Duration.ofSeconds(60);

	/** With these answers the email certainly did not leave. */
	private static final Set<String> NOT_SENT = Set.of(Code.PERMISSION_DENIED.name(), Code.INVALID_ARGUMENTS.name(),
			Code.NOT_FOUND.name(), Code.INVALID_TOOL.name());

	private final ApprovalService approvals;

	private final ToolExecutor tools;

	private final TypedAddresses addresses;

	/** What this process is sending right now. */
	private final Set<UUID> running = ConcurrentHashMap.newKeySet();

	EmailSender(ApprovalService approvals, ToolExecutor tools, TypedAddresses addresses) {
		this.approvals = approvals;
		this.tools = tools;
		this.addresses = addresses;
	}

	/**
	 * Returns after the result is known. A card that was decided before, or whose time is over, is returned as it is.
	 * {@code subject} is null for a reply. Empty when the user has no such card.
	 * @throws InvalidContentException when the content cannot be sent; the card still waits
	 */
	public Optional<Card> approve(UUID userId, UUID id, String text, String subject) {
		Card card = approvals.find(userId, id).orElse(null);
		if (card == null) {
			return Optional.empty();
		}
		if (card.state() == State.WAITING && card.email() != null && !card.hasEvents()) {
			check(card, text, subject);
			running.add(id);
			try {
				if (approvals.approve(card, (subject != null) ? subject : card.email().subject(), text)) {
					send(approvals.find(userId, id).orElseThrow());
				}
			}
			finally {
				running.remove(id);
			}
		}
		return approvals.find(userId, id);
	}

	private static void check(Card card, String text, String subject) {
		if (!ApprovalService.isText(text)) {
			throw new InvalidContentException("INVALID_TEXT");
		}
		if ((card.action() == Action.SEND_REPLY) ? subject != null : !ApprovalService.isSubject(subject)) {
			throw new InvalidContentException("INVALID_SUBJECT");
		}
	}

	private void send(Card card) {
		Draft email = card.email();
		if (email == null) {
			// Google was disconnected a moment ago
			approvals.failed(card.id());
			return;
		}
		// Checked again, so that a mistake in an earlier step cannot bring in an address
		if (card.action() == Action.SEND_NEW_EMAIL && !addresses.isTyped(card.runId(), email.recipient())) {
			approvals.failed(card.id());
			return;
		}
		Map<String, Object> arguments = new LinkedHashMap<>();
		if (card.action() == Action.SEND_REPLY) {
			arguments.put("message_id", email.messageId());
			arguments.put("thread_id", email.threadId());
		}
		arguments.put("to", email.recipient());
		arguments.put("subject", email.subject());
		arguments.put("text", email.text());
		arguments.put("approval_id", card.id().toString());
		ToolResult result = tools.callApproved(card.runId(), ApprovalService.tool(card.action()), arguments);
		if (!result.error()) {
			approvals.sent(card.id(), result.content().path("id").asString());
		}
		else if (NOT_SENT.contains(result.errorCode())) {
			approvals.failed(card.id());
		}
		else if (!wasFound(card, look(card))) {
			approvals.unknown(card.id());
		}
	}

	/** Finds out what became of emails whose sending was interrupted, and ends the cards whose time is over. */
	public void settle(UUID conversationId) {
		approvals.expire(conversationId);
		for (Card card : approvals.sending(conversationId)) {
			if (card.hasEvents() || running.contains(card.id()) || card.decidedAt().isAfter(Instant.now().minus(LONGEST))) {
				continue;
			}
			ToolResult found = look(card);
			if (found.error()) {
				approvals.unknown(card.id());
			}
			else if (!wasFound(card, found)) {
				approvals.failed(card.id());
			}
		}
	}

	private ToolResult look(Card card) {
		return tools.findSent(card.runId(), card.id(), card.decidedAt().minusSeconds(60));
	}

	private boolean wasFound(Card card, ToolResult result) {
		String id = result.error() ? "" : result.content().path("id").asString("");
		if (!id.isEmpty()) {
			approvals.sent(card.id(), id);
		}
		return !id.isEmpty();
	}

}
