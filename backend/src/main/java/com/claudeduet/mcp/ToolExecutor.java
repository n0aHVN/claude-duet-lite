package com.claudeduet.mcp;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolPolicy.Permission;
import com.claudeduet.mcp.ToolPolicy.Rule;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.AuditTrail.ToolCall;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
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

	private final ToolPolicy policy;

	private final ToolDefinitions definitions;

	private final RunRepository runs;

	private final GoogleConnectionService connections;

	private final McpToolClient client;

	private final AuditTrail audit;

	private final SavedReads saved;

	public ToolExecutor(ToolPolicy policy, ToolDefinitions definitions, RunRepository runs, GoogleConnectionService connections,
			McpToolClient client, AuditTrail audit, SavedReads saved) {
		this.policy = policy;
		this.definitions = definitions;
		this.runs = runs;
		this.connections = connections;
		this.client = client;
		this.audit = audit;
		this.saved = saved;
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
