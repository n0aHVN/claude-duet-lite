package com.claudeduet.agent;

import java.util.List;
import java.util.Map;

import com.claudeduet.grounding.Passages.Passage;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * One statement of a worker, as the model wrote it. It is untrusted until {@link FindingCheck} has checked it.
 *
 * @param sources labels of items that the worker read
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record Finding(List<Quote> quotes, String statement, @JsonProperty("source_labels") List<String> sources,
		boolean uncertain) {

	/** Words that the model copied from an opened email. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	public record Quote(String sourceLabel, String quote) {

		@Override
		public String toString() {
			return "Quote[" + sourceLabel + "]";
		}

	}

	/**
	 * A finding whose sources and quotes were found.
	 *
	 * @param label such as E1 for emails
	 * @param places where the quoted words are, by the label of the source
	 */
	public record Checked(String label, Finding finding, Map<String, Passage> places) {
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "Finding" + sources;
	}

}
