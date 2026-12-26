package com.claudeduet.observability;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.Span.Decision;
import com.claudeduet.persistence.SpanRepository;
import org.springframework.stereotype.Component;

/** Records each tool call of a run, also a refused one, without search words, senders, message IDs or results. */
@Component
public class AuditTrail {

	static final String TYPE = "TOOL";

	/**
	 * @param known names of the arguments that the tool has
	 * @param open those whose value may be kept
	 * @param decision {@code DENY} when the call was refused before it was made
	 * @param errorCode null when the call succeeded
	 */
	public record ToolCall(String tool, Map<String, Object> arguments, Set<String> known, Set<String> open,
			Decision decision, String outcome, String errorCode, Duration duration) {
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
