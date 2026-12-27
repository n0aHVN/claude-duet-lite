package com.claudeduet.api;

import java.time.ZoneId;
import java.util.List;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;

/** One source below a reply. {@code line} is written by code. The text of an email is read only when the source is opened. */
record SourceResponse(int position, SourceType type, String line) {

	static List<SourceResponse> of(Run run, List<Evidence> sources, ZoneId zone) {
		return sources.stream()
			.map(source -> new SourceResponse(source.getKey().position(), source.getSourceType(),
					FoundEntries.sourceLine(source, run.getStartedAt(), zone)))
			.toList();
	}

}
