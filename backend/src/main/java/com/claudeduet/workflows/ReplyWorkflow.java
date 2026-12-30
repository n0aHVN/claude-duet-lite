package com.claudeduet.workflows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.Draft;
import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Email;
import com.claudeduet.connectors.gmail.OutgoingMessage;
import com.claudeduet.connectors.gmail.OutgoingMessage.Address;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.harness.Outcome;
import com.claudeduet.harness.SearchValues;
import com.claudeduet.harness.SearchValues.Search;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.workflows.ReplyWriter.Written;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Writes a reply to one email and hands it over for a card. It cannot send. Recipient and subject come from the opened
 * email, never from a model. Contract: specs/005-approval-send-reply/contracts/reply-writing.md
 */
@Component
public class ReplyWorkflow {

	private static final int MOST_FOUND = 5;

	private static final int MAX_NAME = 200;

	private static final int MAX_SUBJECT = 500;

	/** Either an email to answer, or how the run ends without one. */
	private record Target(String messageId, Outcome end) {
	}

	private final ReplyWriter writer;

	private final SearchValues values;

	private final ToolExecutor tools;

	private final ApprovalService approvals;

	private final GoogleConnectionService connections;

	private final KeptEmails kept;

	private final AppUserRepository users;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	private final Duration longestRead;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	ReplyWorkflow(ReplyWriter writer, ModelClient model, ToolDefinitions definitions, ToolExecutor tools,
			ApprovalService approvals, GoogleConnectionService connections, KeptEmails kept, AppUserRepository users,
			ModelCallRecorder recorder, AuditTrail audit, @Value("${app.mcp.timeout}") Duration longestRead,
			@Value("${app.time-zone}") String zone) {
		this.clock = UserClock.of(zone);
		this.writer = writer;
		this.values = new SearchValues(model, definitions, clock);
		this.tools = tools;
		this.approvals = approvals;
		this.connections = connections;
		this.kept = kept;
		this.users = users;
		this.recorder = recorder;
		this.audit = audit;
		this.longestRead = longestRead;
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
		Target target = target(run, before, named, card, budget);
		if (target.end() != null) {
			return target.end();
		}

		ToolResult opened = read(run.getId(), ToolDefinitions.GMAIL_GET, Map.of("message_id", target.messageId()), budget);
		if (opened.error()) {
			return notRead(opened);
		}
		FoundEntries entries = FoundEntries.of(opened.content(), clock.getZone());
		String id = entries.ids().iterator().next();
		List<Evidence> evidence = List.of(entries.evidence(run.getId(), 1, id));
		Email email = kept.find(run.getUserId(), List.of(target.messageId())).get(target.messageId());
		Address sender = (email != null) ? OutgoingMessage.address(email.sender()).orElse(null) : null;
		if (sender == null) {
			return notPossible("I cannot answer this email, because it has no sender address that I can write to.", evidence);
		}
		if (users.findById(run.getUserId()).map(AppUser::getEmail).filter(sender.address()::equalsIgnoreCase).isPresent()) {
			return notPossible("You wrote this email yourself. I can only answer an email from somebody else.", evidence);
		}

		boolean changesCard = card != null && card.action() == Action.SEND_REPLY && card.email() != null
				&& card.email().messageId().equals(target.messageId());
		long start = System.nanoTime();
		Written written = writer.write(
				Map.of("now", UserClock.describe(now(budget), clock.getZone()), "card", (card != null) ? "waiting" : ReplyWriter.NONE,
						"sender", email.sender(), "subject", (email.subject() != null) ? email.subject() : ReplyWriter.NONE, "date",
						(email.receivedAt() != null) ? UserClock.describe(email.receivedAt(), clock.getZone()) : ReplyWriter.NONE,
						"email", opened.content().path("records").path(0).path("excerpt").asString(""), "earlier_messages",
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
					List.of(), new Draft(target.messageId(), email.threadId(), sender.address(), name(sender), subject(email.subject()),
							written.text()));
		};
	}

	/** What the conversation names comes first, then the email of the waiting card, then a search. */
	private Target target(Run run, ConversationContext before, List<KnownItem> named, Card card, RunBudget budget) {
		List<KnownItem> emails = emails(named);
		if (emails.isEmpty() && before.lastReply() != ConversationContext.LastReply.NONE) {
			if (card != null && card.action() == Action.SEND_REPLY && card.email() != null) {
				return new Target(card.email().messageId(), null);
			}
			emails = emails(before.lastItems());
		}
		if (emails.size() == 1) {
			return new Target(emails.getFirst().evidence().getProviderId(), null);
		}
		return (emails.size() > 1) ? new Target(null, whichOne(run, emails.stream().map(KnownItem::evidence).toList()))
				: search(run, before, budget);
	}

	private static List<KnownItem> emails(List<KnownItem> items) {
		return items.stream().filter(item -> item.evidence().getSourceType() == SourceType.GMAIL).toList();
	}

	private Target search(Run run, ConversationContext before, RunBudget budget) {
		Instant now = now(budget);
		Search search = values.propose(SourceType.GMAIL, values.context(SourceType.GMAIL,
				"Find the email that this message wants to answer. Never search for words of the answer.\n" + run.getRequest(),
				before.messages(), now), now, recorder.forRun(run.getId()), budget);
		if (search == null) {
			return new Target(null, new Outcome(Status.FAILED, Outcome.INVALID_ARGUMENTS,
					"I could not work out which email you mean. Please name its sender or subject."));
		}
		ToolResult result = read(run.getId(), search.tool(), search.received(MOST_FOUND), budget);
		if (result.error()) {
			return new Target(null, notRead(result));
		}
		FoundEntries found = FoundEntries.of(result.content(), clock.getZone());
		List<String> ids = List.copyOf(found.ids());
		if (ids.isEmpty()) {
			return new Target(null, new Outcome(Status.COMPLETED, Outcome.NOT_FOUND, "I found no matching email " + search.period()
					+ ", so I wrote no reply. Please name the sender, the subject or the day."));
		}
		if (ids.size() == 1) {
			return new Target(ids.getFirst().substring(ids.getFirst().indexOf(':') + 1), null);
		}
		return new Target(null, whichOne(run, ids.stream().map(id -> found.evidence(run.getId(), ids.indexOf(id) + 1, id)).toList()));
	}

	/** The emails become sources of the question, so that "the first one" can be understood. */
	private Outcome whichOne(Run run, List<Evidence> emails) {
		List<Evidence> most = emails.subList(0, Math.min(MOST_FOUND, emails.size()));
		StringBuilder question = new StringBuilder("Which email should I answer?");
		most.forEach(email -> question.append("\n- ").append(FoundEntries.sourceLine(email, Instant.MIN, clock.getZone())));
		return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, question.toString(),
				most.stream()
					.map(email -> Evidence.email(run.getId(), most.indexOf(email) + 1, email.getProviderId(), email.getRetrievedAt(),
							email.getSender(), email.getSubject(), email.getSentAt()))
					.toList());
	}

	private ToolResult read(UUID runId, String tool, Map<String, Object> arguments, RunBudget budget) {
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read Gmail");
		}
		return tools.call(runId, tool, arguments);
	}

	private static Outcome notRead(ToolResult result) {
		return Code.NOT_FOUND.name().equals(result.errorCode())
				? new Outcome(Status.COMPLETED, Outcome.NOT_FOUND, "This email is no longer in Gmail, so I wrote no reply.")
				: new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED,
						result.content().path("message").asString() + ". I wrote no reply.");
	}

	static Outcome sendingNotAllowed() {
		return new Outcome(Status.FAILED, Outcome.SENDING_NOT_ALLOWED, "I am not allowed to send email yet, so I wrote nothing."
				+ " Open the start page, connect Google again and allow sending. Then ask me once more.");
	}

	private static Outcome notPossible(String reason, List<Evidence> evidence) {
		return new Outcome(Status.COMPLETED, Outcome.EMAIL_NOT_POSSIBLE, reason, evidence);
	}

	private Instant now(RunBudget budget) {
		return budget.now(clock).truncatedTo(ChronoUnit.SECONDS);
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
