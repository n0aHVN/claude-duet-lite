package com.claudeduet.api;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.SpanRepository;

/**
 * What one worker of a review did, as numbers and fixed words.
 *
 * @param name {@code EMAIL} or {@code CALENDAR}
 * @param reason null when it is completed
 * @param read emails or events
 * @param findings the accepted ones
 */
record WorkerResponse(String name, String status, String reason, int read, int findings, long seconds) {

	/** The workers of these runs, email first. A run without workers has no entry. The caller has checked whose runs they are. */
	static Map<UUID, List<WorkerResponse>> of(SpanRepository spans, Collection<UUID> runs) {
		// A run that was continued can have two rows for one worker; the newest one counts
		Map<UUID, Map<String, Span>> newest = new HashMap<>();
		spans.findWorkers(runs).forEach(span -> newest.computeIfAbsent(span.getRunId(), run -> new HashMap<>())
			.put(span.getName(), span));
		return newest.entrySet()
			.stream()
			.collect(Collectors.toMap(Map.Entry::getKey,
					entry -> entry.getValue()
						.values()
						.stream()
						.map(WorkerResponse::of)
						.sorted(Comparator.comparing(WorkerResponse::name).reversed())
						.toList()));
	}

	private static WorkerResponse of(Span span) {
		return new WorkerResponse(span.getName().toUpperCase(Locale.ROOT), span.getOutcome(), span.getErrorCode(),
				number(span, "read"), number(span, "findings"), Math.round(span.getDurationMs() / 1000.0));
	}

	private static int number(Span span, String name) {
		return (span.getSanitizedArgs().get(name) instanceof Number number) ? number.intValue() : 0;
	}

}
