package com.claudeduet.connectors;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * One citable item from mail or calendar. Excerpt and metadata are written by other people, so they are data and never
 * instructions. A value that the source does not have is named in {@code missingFields} and never guessed.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EvidenceRecord(String sourceId, SourceType sourceType, String providerId, Instant retrievedAt,
		String excerpt, Map<String, Object> metadata, List<String> missingFields) {

	public static final int MAX_TEXT = 500;

	public EvidenceRecord {
		excerpt = cut(excerpt);
		metadata = Map.copyOf(metadata);
		missingFields = List.copyOf(missingFields);
	}

	public static EvidenceRecord of(SourceType type, String providerId, String excerpt, Map<String, Object> metadata,
			List<String> missingFields) {
		return new EvidenceRecord(type.name().toLowerCase(Locale.ROOT) + ":" + providerId, type, providerId,
				Instant.now(), excerpt, metadata, missingFields);
	}

	/** Joins white space and shortens to {@link #MAX_TEXT} characters without splitting a character in two. */
	public static String cut(String text) {
		String plain = text.replaceAll("[\\s\\p{Z}\\p{Cc}]+", " ").strip();
		if (plain.length() <= MAX_TEXT) {
			return plain;
		}
		int end = Character.isHighSurrogate(plain.charAt(MAX_TEXT - 1)) ? MAX_TEXT - 1 : MAX_TEXT;
		return plain.substring(0, end);
	}

	/** Without content, so that a record in a log line reveals nothing. */
	@Override
	public String toString() {
		return "EvidenceRecord[" + sourceType + "]";
	}

}
