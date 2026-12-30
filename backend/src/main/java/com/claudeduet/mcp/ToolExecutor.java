package com.claudeduet.mcp;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import com.claudeduet.approval.Fingerprint;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolPolicy.Permission;
import com.claudeduet.mcp.ToolPolicy.Rule;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.AuditTrail.ToolCall;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.ApprovalRepository;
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

	private final RunStepRepository steps;

	public ToolExecutor(ToolPolicy policy, ToolDefinitions definitions, RunRepository runs, GoogleConnectionService connections,
			McpToolClient client, AuditTrail audit, SavedReads saved, ApprovalRepository approvals,
			RunStepRepository steps) {
		this.policy = policy;
		this.definitions = definitions;
		this.runs = runs;
		this.connections = connections;
		this.client = client;
		this.audit = audit;
		this.saved = saved;
		this.approvals = approvals;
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

	/**
	 * The only way to run a tool that needs approval, and only one time for each run. The arguments must be exactly what the
	 * user approved a moment ago. Nothing was sent when the error is {@code PERMISSION_DENIED}, {@code INVALID_ARGUMENTS}
	 * or {@code NOT_FOUND}.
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
					|| connections.findUsable(run.getUserId(), GoogleConnectionService.GMAIL_SCOPE).isEmpty()) {
				throw ConnectorException.sendingNotAllowed();
			}
			if (steps.startChange(runId, SEND_EMAIL, Instant.now()) == 0) {
				throw new ConnectorException(Code.RESULT_UNKNOWN, definition.source(), "It was tried before");
			}
			decision = Decision.ALLOW;
			result = client.call(run.getUserId(), tool, arguments);
			if (!result.error()) {
				steps.save(RunStep.change(runId, SEND_EMAIL, Map.of("id", result.content().path("id").asString())));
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
			.filter(approval -> approval.getFingerprint()
				.equals(Fingerprint.of(run.getUserId(), run.getId(), tool, (String) arguments.get("message_id"),
						(String) arguments.get("to"), (String) arguments.get("subject"), (String) arguments.get("text"))))
			.isPresent();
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
