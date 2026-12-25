package com.claudeduet.connectors;

import java.util.List;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * What a read found. {@code EMPTY} means that the source was read and has no match; a failure is always a
 * {@link ConnectorException}. {@code moreAvailable} says that the result was cut at the requested number.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ReadResult(Status status, List<EvidenceRecord> records, boolean moreAvailable) {

	public enum Status {

		OK, EMPTY

	}

	public static ReadResult of(List<EvidenceRecord> records, boolean moreAvailable) {
		return new ReadResult(records.isEmpty() ? Status.EMPTY : Status.OK, List.copyOf(records), moreAvailable);
	}

}
