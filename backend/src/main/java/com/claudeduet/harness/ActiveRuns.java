package com.claudeduet.harness;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import com.claudeduet.mcp.SavedReads;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.RunStepRepository;
import org.springframework.stereotype.Component;

/**
 * The runs that this process is handling, with their steps. An open run that is not here was interrupted. Only one request
 * at a time can handle a run.
 */
@Component
public class ActiveRuns implements SavedReads {

	private final Map<UUID, StepLog> logs = new ConcurrentHashMap<>();

	private final RunStepRepository steps;

	public ActiveRuns(RunStepRepository steps) {
		this.steps = steps;
	}

	/** Empty when the run is already being handled. Otherwise {@link #end} must follow. */
	public Optional<StepLog> start(UUID runId) {
		StepLog log = new StepLog(runId, steps);
		return (logs.putIfAbsent(runId, log) == null) ? Optional.of(log) : Optional.empty();
	}

	public void end(UUID runId) {
		logs.remove(runId);
	}

	public boolean isActive(UUID runId) {
		return logs.containsKey(runId);
	}

	@Override
	public ToolResult read(UUID runId, String scope, String tool, Map<String, Object> arguments, Supplier<ToolResult> read) {
		StepLog log = logs.get(runId);
		return (log != null) ? log.read(scope, tool, arguments, read) : read.get();
	}

}
