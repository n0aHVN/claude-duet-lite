package com.claudeduet.mcp;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import com.claudeduet.approval.Fingerprint;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.calendar.CalendarConnector;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolPolicy.Permission;
import com.claudeduet.mcp.ToolPolicy.Rule;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.AuditTrail.ToolCall;
import com.claudeduet.persistence.Approval;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.ApprovalRepository;
import com.claudeduet.persistence.CalendarChange;
import com.claudeduet.persistence.CalendarChangeRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.RunStep;
import com.claudeduet.persistence.RunStepRepository;
import com.claudeduet.persistence.Span.Decision;
import com.claudeduet.security.GoogleConnectionService;
import org.springframework.stereotype.Component;

/**
 * The only way to use a tool: ask the policy, validate, authorize, call, record. A failure is a result and not an
 * exception, so that the
 * model can react to it. Nothing is tried again here, because the connector has already done that.
 */
@Component
public class ToolExecutor {

	/** Recorded instead of a name that is not registered, because a model could put any text there. */
	private static final String UNKNOWN = "unknown_tool";

	/** The action did not run, because the user has to approve it first. */
	public static final String APPROVAL_REQUIRED = "APPROVAL_REQUIRED";

	/** Key of the sending in the steps of its run. It is there once, so nothing is sent twice. */
	static final String SEND_EMAIL = "send-email";

	/** The same for each event, followed by its position on the card. */
	static final String CREATE_EVENT = "create-event-";

	static final String MOVE_EVENT = "move-event-";

	/** Between the press of the button and the sending. */
	private static final Duration APPROVAL_LASTS = Duration.ofSeconds(60);

	private final ToolPolicy policy;

	private final ToolDefinitions definitions;

	private final RunRepository runs;

	private final GoogleConnectionService connections;

	private final McpToolClient client;

	private final AuditTrail audit;

	private final SavedReads saved;

	private final ApprovalRepository approvals;

	private final CalendarChangeRepository changes;

	private final RunStepRepository steps;

	public ToolExecutor(ToolPolicy policy, ToolDefinitions definitions, RunRepository runs, GoogleConnectionService connections,
			McpToolClient client, AuditTrail audit, SavedReads saved, ApprovalRepository approvals,
			CalendarChangeRepository changes, RunStepRepository steps) {
		this.policy = policy;
		this.definitions = definitions;
		this.runs = runs;
		this.connections = connections;
		this.client = client;
		this.audit = audit;
		this.saved = saved;
		this.approvals = approvals;
		this.changes = changes;
		this.steps = steps;
	}

	/** {@code arguments} may come from a model. The user is always the owner of the run. */
	public ToolResult call(UUID runId, String tool, Map<String, Object> arguments) {
		return call(runId, tool, arguments, null);
	}

	/** {@code step} is the step of the agent that asked for this call. */
	public ToolResult call(UUID runId, String tool, Map<String, Object> arguments, Integer step) {
		return call(runId, Caller.APP, tool, arguments, step, false);
	}

	/** {@code caller} is set by code. A tool of another caller is refused, also when a model names it. */
	public ToolResult call(UUID runId, Caller caller, String tool, Map<String, Object> arguments, Integer step) {
		return call(runId, caller, tool, arguments, step, false);
	}

	/**
	 * Reads one email again after its run has ended, because the user opens a source. The caller has checked that the run
	 * belongs to the user and names this email.
	 */
	public ToolResult openSource(UUID runId, String messageId) {
		return call(runId, Caller.APP, ToolDefinitions.GMAIL_GET, Map.of("message_id", messageId), null, true);
	}

	/** Looks whether an approved email was sent, after its run has ended. */
	public ToolResult findSent(UUID runId, UUID approvalId, Instant since) {
		return call(runId, Caller.APPROVAL, ToolDefinitions.GMAIL_FIND_SENT,
				Map.of("approval_id", approvalId.toString(), "since", since.truncatedTo(ChronoUnit.SECONDS).toString()), null, true);
	}

	/** Reads one event as it is now. The run may have ended. */
	public ToolResult findEvent(UUID runId, String eventId) {
		return call(runId, Caller.APPROVAL, ToolDefinitions.CALENDAR_FIND, Map.of("event_id", eventId), null, true);
	}

	/** Looks for events with these words, for the event that an email moves. */
	public ToolResult searchEvents(UUID runId, String keywords, OffsetDateTime from, OffsetDateTime to) {
		return call(runId, Caller.APPROVAL, ToolDefinitions.CALENDAR_SEARCH, Map.of("keywords", keywords, "from",
				from.toString(), "to", to.toString(), "max_results", CalendarConnector.MAX_RESULTS), null, true);
	}

	/** Reads the calendar for the checks of a card. The run may have ended, and nothing is saved for a continued run. */
	public ToolResult listEvents(UUID runId, OffsetDateTime from, OffsetDateTime to) {
		return call(runId, Caller.APPROVAL, ToolDefinitions.CALENDAR_LIST, Map.of("from", from.toString(), "to", to.toString(),
				"max_results", CalendarConnector.MAX_RESULTS), null, true);
	}

	/**
	 * The only way to run a tool that needs approval, and only one time for each email or event. The arguments must be exactly what the
	 * user approved a moment ago. Nothing was sent or changed when the error is {@code PERMISSION_DENIED}, {@code INVALID_ARGUMENTS},
	 * {@code NOT_FOUND} or {@code CHANGED_MEANWHILE}.
	 */
	public ToolResult callApproved(UUID runId, String tool, Map<String, Object> arguments) {
		long start = System.nanoTime();
		Run run = runs.findById(runId).orElseThrow(() -> new IllegalArgumentException("There is no such run"));
		Decision decision = Decision.DENY;
		ToolResult result;
		try {
			Rule rule = policy.find(Caller.APPROVAL, tool).orElse(null);
			Definition definition = definitions.find(tool).orElse(null);
			if (rule == null || definition == null || rule.permission() != Permission.ASK) {
				throw new ConnectorException(Code.PERMISSION_DENIED, null, "This is not an action that can be approved");
			}
			definition.check(arguments);
			if (!isApproved(run, tool, arguments)) {
				throw new ConnectorException(Code.PERMISSION_DENIED, definition.source(), "The user did not approve exactly this");
			}
			if (connections.findUsable(run.getUserId(), definition.scope()).isEmpty()
					|| connections.findUsable(run.getUserId(), readScope(definition.source())).isEmpty()) {
				throw ConnectorException.changeNotAllowed(definition.source());
			}
			String key = stepKey(tool, arguments);
			if (steps.startChange(runId, key, Instant.now()) == 0) {
				throw new ConnectorException(Code.RESULT_UNKNOWN, definition.source(), "It was tried before");
			}
			decision = Decision.ALLOW;
			result = client.call(run.getUserId(), tool, arguments);
			if (!result.error()) {
				// The ID of an event follows from the approval, so it is not saved
				steps.save(RunStep.change(runId, key, result.content().has("id") ? Map.of("id", result.content().path("id").asString())
						: Map.of("done", true)));
			}
		}
		catch (ConnectorException ex) {
			result = ToolResult.failure(ex);
		}
		record(runId, Caller.APPROVAL, tool, arguments, decision, result, start, null);
		return result;
	}

	private boolean isApproved(Run run, String tool, Map<String, Object> arguments) {
		Instant now = Instant.now();
		return approvals.findByIdAndUserId(UUID.fromString((String) arguments.get("approval_id")), run.getUserId())
			.filter(approval -> approval.getRunId().equals(run.getId()) && approval.getState() == State.SENDING)
			.filter(approval -> approval.getDecidedAt().isBefore(approval.getExpiresAt())
					&& approval.getDecidedAt().isAfter(now.minus(APPROVAL_LASTS)))
			.filter(approval -> isEvent(tool) ? isApprovedEvent(run, approval, tool, arguments)
					: approval.getFingerprint()
						.equals(Fingerprint.of(run.getUserId(), run.getId(), tool, (String) arguments.get("message_id"),
								(String) arguments.get("to"), (String) arguments.get("subject"), (String) arguments.get("text"))))
			.isPresent();
	}

	/** The event is ticked and has exactly these values, and the ticked events are together those that were approved. */
	private boolean isApprovedEvent(Run run, Approval approval, String tool, Map<String, Object> arguments) {
		int position = ((Number) arguments.get("position")).intValue();
		List<CalendarChange> ticked = changes.findByKeyApprovalIdOrderByKeyPosition(approval.getId())
			.stream()
			.filter(CalendarChange::isTicked)
			.toList();
		String card = Fingerprint.ofCard(run.getUserId(), run.getId(), ticked.stream().map(CalendarChange::getFingerprint).toList());
		return approval.getFingerprint().equals(card) && ticked.stream()
			.filter(event -> event.getKey().position() == position)
			.anyMatch(event -> event.getFingerprint().equals(fingerprint(run, tool, event.getSourceMessageId(), arguments)));
	}

	/** A move and a new event never have the same one, so no approval counts for the other tool. */
	private static String fingerprint(Run run, String tool, String messageId, Map<String, Object> arguments) {
		int position = ((Number) arguments.get("position")).intValue();
		String start = (String) arguments.get("start");
		String end = (String) arguments.get("end");
		String zone = (String) arguments.get("time_zone");
		return tool.equals(ToolDefinitions.CALENDAR_MOVE)
				? Fingerprint.ofMove(run.getUserId(), run.getId(), position, messageId, (String) arguments.get("event_id"),
						(String) arguments.get("version"), start, end, zone)
				: Fingerprint.ofEvent(run.getUserId(), run.getId(), tool, position, messageId, (String) arguments.get("title"), start,
						end, zone, (String) arguments.get("location"), (String) arguments.get("description"));
	}

	private static boolean isEvent(String tool) {
		return tool.equals(ToolDefinitions.CALENDAR_CREATE) || tool.equals(ToolDefinitions.CALENDAR_MOVE);
	}

	private static String stepKey(String tool, Map<String, Object> arguments) {
		return !isEvent(tool) ? SEND_EMAIL
				: (tool.equals(ToolDefinitions.CALENDAR_MOVE) ? MOVE_EVENT : CREATE_EVENT) + arguments.get("position");
	}

	private static String readScope(SourceType source) {
		return (source == SourceType.GMAIL) ? GoogleConnectionService.GMAIL_SCOPE : GoogleConnectionService.CALENDAR_SCOPE;
	}

	private ToolResult call(UUID runId, Caller caller, String tool, Map<String, Object> arguments, Integer step,
			boolean afterEnd) {
		long start = System.nanoTime();
		Run run = runs.findById(runId).orElseThrow(() -> new IllegalArgumentException("There is no such run"));
		Definition definition = definitions.find(tool).orElse(null);
		Decision decision = Decision.DENY;
		ToolResult result;
		try {
			Rule rule = check(caller, tool, definition, run, arguments, afterEnd);
			if (rule.permission() == Permission.ASK) {
				decision = Decision.ASK;
				result = ToolResult.refusal(APPROVAL_REQUIRED, "This action needs the approval of the user first");
			}
			else {
				authorize(definition, run);
				decision = Decision.ALLOW;
				Supplier<ToolResult> read = () -> client.call(run.getUserId(), tool, arguments);
				result = afterEnd ? read.get() : saved.read(runId, caller.scope(), tool, arguments, read);
			}
		}
		catch (ConnectorException ex) {
			result = ToolResult.failure(ex);
		}
		record(runId, caller, tool, arguments, decision, result, start, step);
		return result;
	}

	/** Records a call that the agent refused before it got here, and returns {@code refusal}. */
	public ToolResult refuse(UUID runId, String tool, Map<String, Object> arguments, Integer step, ToolResult refusal) {
		return refuse(runId, Caller.APP, tool, arguments, step, refusal);
	}

	public ToolResult refuse(UUID runId, Caller caller, String tool, Map<String, Object> arguments, Integer step,
			ToolResult refusal) {
		record(runId, caller, tool, arguments, Decision.DENY, refusal, System.nanoTime(), step);
		return refusal;
	}

	private void record(UUID runId, Caller caller, String tool, Map<String, Object> arguments, Decision decision,
			ToolResult result, long start, Integer step) {
		Definition definition = definitions.find(tool).orElse(null);
		audit.record(runId, new ToolCall(policy.find(tool).map(Rule::tool).orElse(UNKNOWN), arguments,
				(definition != null) ? definition.argumentNames() : Set.of(),
				(definition != null) ? definition.publicArguments() : Set.of(), decision,
				result.error() ? "ERROR" : result.content().path("status").asString(), result.errorCode(),
				Duration.ofNanos(System.nanoTime() - start), step,
				(caller != Caller.APP) ? caller.scope() : null));
	}

	/** The policy comes first. An action that needs approval may have no definition, because nothing can run it yet. */
	private Rule check(Caller caller, String tool, Definition definition, Run run, Map<String, Object> arguments,
			boolean afterEnd) {
		Rule rule = policy.find(tool).orElse(null);
		if (rule == null || (definition == null && rule.permission() == Permission.ALLOW)) {
			throw new ConnectorException(Code.INVALID_TOOL, null,
					"There is no such tool. Available: " + String.join(", ", policy.allowed(caller)));
		}
		if (policy.find(caller, tool).isEmpty()) {
			throw new ConnectorException(Code.PERMISSION_DENIED, null,
					"This tool is not part of your task. Available: " + String.join(", ", policy.allowed(caller)));
		}
		if (definition != null) {
			definition.check(arguments);
		}
		if (run.getStatus() != null && !afterEnd) {
			throw new ConnectorException(Code.PERMISSION_DENIED, (definition != null) ? definition.source() : null,
					"The run has already ended");
		}
		return rule;
	}

	/** {@code GoogleCalls} checks the connection again when it reads, because it can end meanwhile. */
	private void authorize(Definition definition, Run run) {
		if (connections.findUsable(run.getUserId(), definition.scope()).isEmpty()) {
			throw ConnectorException.notAllowed(definition.source());
		}
	}

}
