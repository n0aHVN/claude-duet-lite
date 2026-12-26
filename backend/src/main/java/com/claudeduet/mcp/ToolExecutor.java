package com.claudeduet.mcp;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.AuditTrail.ToolCall;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.Span.Decision;
import com.claudeduet.security.GoogleConnectionService;
import org.springframework.stereotype.Component;

/**
 * The only way to use a tool: validate, authorize, call, record. A failure is a result and not an exception, so that the
 * model can react to it. Nothing is tried again here, because the connector has already done that.
 */
@Component
public class ToolExecutor {

	/** Recorded instead of a name that is not registered, because a model could put any text there. */
	private static final String UNKNOWN = "unknown_tool";

	private final ToolDefinitions definitions;

	private final RunRepository runs;

	private final GoogleConnectionService connections;

	private final McpToolClient client;

	private final AuditTrail audit;

	public ToolExecutor(ToolDefinitions definitions, RunRepository runs, GoogleConnectionService connections,
			McpToolClient client, AuditTrail audit) {
		this.definitions = definitions;
		this.runs = runs;
		this.connections = connections;
		this.client = client;
		this.audit = audit;
	}

	/** {@code arguments} may come from a model. The user is always the owner of the run. */
	public ToolResult call(UUID runId, String tool, Map<String, Object> arguments) {
		return call(runId, tool, arguments, null);
	}

	/** {@code step} is the step of the agent that asked for this call. */
	public ToolResult call(UUID runId, String tool, Map<String, Object> arguments, Integer step) {
		long start = System.nanoTime();
		Run run = runs.findById(runId).orElseThrow(() -> new IllegalArgumentException("There is no such run"));
		Definition definition = definitions.find(tool).orElse(null);
		Decision decision = Decision.DENY;
		ToolResult result;
		try {
			check(definition, run, arguments);
			decision = Decision.ALLOW;
			result = client.call(run.getUserId(), tool, arguments);
		}
		catch (ConnectorException ex) {
			result = ToolResult.failure(ex);
		}
		record(runId, definition, arguments, decision, result, start, step);
		return result;
	}

	/** Records a call that the agent refused before it got here, and returns {@code refusal}. */
	public ToolResult refuse(UUID runId, String tool, Map<String, Object> arguments, Integer step, ToolResult refusal) {
		record(runId, definitions.find(tool).orElse(null), arguments, Decision.DENY, refusal, System.nanoTime(), step);
		return refusal;
	}

	private void record(UUID runId, Definition definition, Map<String, Object> arguments, Decision decision,
			ToolResult result, long start, Integer step) {
		audit.record(runId, new ToolCall((definition != null) ? definition.name() : UNKNOWN, arguments,
				(definition != null) ? definition.argumentNames() : Set.of(),
				(definition != null) ? definition.publicArguments() : Set.of(), decision,
				result.error() ? "ERROR" : result.content().path("status").asString(), result.errorCode(),
				Duration.ofNanos(System.nanoTime() - start), step));
	}

	private void check(Definition definition, Run run, Map<String, Object> arguments) {
		if (definition == null) {
			throw new ConnectorException(Code.INVALID_TOOL, null, "There is no such tool. Available: "
					+ definitions.all().stream().map(Definition::name).collect(Collectors.joining(", ")));
		}
		definition.check(arguments);
		authorize(definition, run);
	}

	/** {@code GoogleCalls} checks the connection again when it reads, because it can end meanwhile. */
	private void authorize(Definition definition, Run run) {
		if (run.getStatus() != null) {
			throw new ConnectorException(Code.PERMISSION_DENIED, definition.source(), "The run has already ended");
		}
		if (connections.findUsable(run.getUserId(), definition.scope()).isEmpty()) {
			throw ConnectorException.notAllowed(definition.source());
		}
	}

}
