package com.claudeduet.observability;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.llm.RunBudget.Used;
import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.Span.Decision;
import com.claudeduet.persistence.SpanRepository;
import org.springframework.stereotype.Component;

/** Records each tool call of a run, also a refused one, without search words, senders, message IDs or results. */
@Component
public class AuditTrail {

	static final String TYPE = "TOOL";

	static final String AGENT = "AGENT";

	static final String STAGE = "STAGE";

	static final String WORKER = "WORKER";

	static final String REVIEW = "REVIEW";

	static final String APPROVAL = "APPROVAL";

	/**
	 * @param known names of the arguments that the tool has
	 * @param open those whose value may be kept
	 * @param decision {@code ALLOW} when the call was made, {@code ASK} when it waits for approval, otherwise {@code DENY}
	 * @param errorCode null when the call succeeded
	 * @param step number of the step of an agent that asked for it, otherwise null
	 * @param worker name of the worker that asked for it, otherwise null
	 */
	public record ToolCall(String tool, Map<String, Object> arguments, Set<String> known, Set<String> open,
			Decision decision, String outcome, String errorCode, Duration duration, Integer step, String worker) {
	}

	private final SpanRepository spans;

	public AuditTrail(SpanRepository spans) {
		this.spans = spans;
	}

	/** Fails when the call cannot be saved: a call without a record must not give a result. */
	public void record(UUID runId, ToolCall call) {
		spans.save(new Span(runId, TYPE, call.tool(), sanitize(call), call.decision(), call.outcome(), call.errorCode(),
				call.duration().toMillis()));
	}

	/** Why an agent ended, with what it used. */
	public void exit(UUID runId, String reason, Used used, Duration duration) {
		spans.save(new Span(runId, AGENT, "exit", Map.of("steps", used.steps(), "tokens", used.tokens(), "cost_usd",
				used.costUsd()), null, reason, null, duration.toMillis()));
	}

	/** An interrupted run goes on. {@code steps} is how many saved steps it has. */
	public void resumed(UUID runId, int steps) {
		spans.save(new Span(runId, AGENT, "resume", Map.of("saved_steps", steps), null, "RESUMED", null, 0));
	}

	/** A plan of the agent, with the state of each step so far. */
	public void plan(UUID runId, int number, List<String> steps) {
		spans.save(new Span(runId, AGENT, "plan", Map.of("plan", number, "steps", steps), null, "PLANNED", null, 0));
	}

	/** The history of an agent was shortened. The tokens are an estimate. */
	public void compaction(UUID runId, int before, int after, int droppedPreviews, boolean summarised) {
		spans.save(new Span(runId, AGENT, "compaction", Map.of("tokens_before", before, "tokens_after", after, "dropped_previews",
				droppedPreviews, "summarised", summarised), null, "SHORTENED", null, 0));
	}

	/** One stage of a workflow. {@code counts} holds numbers and fixed names, never content. */
	public void stage(UUID runId, String name, String outcome, String errorCode, Map<String, Object> counts,
			Duration duration) {
		spans.save(new Span(runId, STAGE, name, counts, null, outcome, errorCode, duration.toMillis()));
	}

	/** How a worker of a review ended. {@code details} holds its task and what it did as numbers and fixed words. */
	public void worker(UUID runId, String name, String status, String reason, Map<String, Object> details,
			Duration duration) {
		spans.save(new Span(runId, WORKER, name, details, null, status, reason, duration.toMillis()));
	}

	/** A review showed two sources that contradict each other. {@code email} and {@code event} are source numbers of the reply. */
	public void disagreement(UUID runId, String about, int email, int event) {
		spans.save(new Span(runId, REVIEW, "disagreement", Map.of("about", about, "email_source", email, "event_source", event),
				null, "LEFT_TO_USER", null, 0));
	}

	/**
	 * A card has a new state. {@code details} holds the length of the text and whether it was edited, never content.
	 * {@code decision} is null when neither the user nor the app decided whether the action may run.
	 */
	public void card(UUID runId, String action, String state, Decision decision, Map<String, Object> details) {
		spans.save(new Span(runId, APPROVAL, action, details, decision, state, null, 0));
	}

	/** Which arguments were used, with the value of harmless ones and the length of the others. */
	private static Map<String, Object> sanitize(ToolCall call) {
		Map<String, Object> kept = new LinkedHashMap<>();
		int unknown = 0;
		for (Map.Entry<String, Object> argument : call.arguments().entrySet()) {
			if (!call.known().contains(argument.getKey())) {
				// A model could put any text into a name
				unknown++;
				continue;
			}
			Object value = argument.getValue();
			boolean keep = call.open().contains(argument.getKey()) && harmless(value);
			kept.put(argument.getKey(), keep ? value : Map.of("length", String.valueOf(value).length()));
		}
		if (unknown > 0) {
			kept.put("unknown_arguments", unknown);
		}
		if (call.step() != null) {
			kept.put("step", call.step());
		}
		if (call.worker() != null) {
			kept.put("worker", call.worker());
		}
		return kept;
	}

	/** A value of another type was refused and can be any text. */
	private static boolean harmless(Object value) {
		return value instanceof Number || value instanceof Boolean || (value instanceof String text && isTime(text));
	}

	private static boolean isTime(String text) {
		try {
			OffsetDateTime.parse(text);
			return true;
		}
		catch (DateTimeException ex) {
			return false;
		}
	}

}
