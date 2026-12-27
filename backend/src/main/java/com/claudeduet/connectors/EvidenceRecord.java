package com.claudeduet.connectors;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * One citable item from mail or calendar. Excerpt and metadata are written by other people, so they are data and never
 * instructions. A value that the source does not have is named in {@code missingFields} and never guessed.
 * {@code truncated} is set only for an opened email and says whether its text goes on.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EvidenceRecord(String sourceId, SourceType sourceType, String providerId, Instant retrievedAt,
		String excerpt, @JsonInclude(JsonInclude.Include.NON_NULL) Boolean truncated, Map<String, Object> metadata,
		List<String> missingFields) {

	/** Length of a preview and of every other text. */
	public static final int MAX_TEXT = 500;

	/** Length of the text of an opened email. */
	public static final int MAX_OPENED = 10_000;

	public EvidenceRecord {
		excerpt = cut(excerpt, (truncated != null) ? MAX_OPENED : MAX_TEXT);
		metadata = Map.copyOf(metadata);
		missingFields = List.copyOf(missingFields);
	}

	public static EvidenceRecord of(SourceType type, String providerId, String excerpt, Map<String, Object> metadata,
			List<String> missingFields) {
		return new EvidenceRecord(type.name().toLowerCase(Locale.ROOT) + ":" + providerId, type, providerId,
				Instant.now(), excerpt, null, metadata, missingFields);
	}

	/** The same item with its whole text, up to {@link #MAX_OPENED} characters. */
	public EvidenceRecord opened(String text) {
		return opened(text, plain(text).length() > MAX_OPENED);
	}

	/** For a text that was shortened before. {@code longer} says whether the email goes on after it. */
	public EvidenceRecord opened(String text, boolean longer) {
		return new EvidenceRecord(sourceId, sourceType, providerId, retrievedAt, text, longer, metadata, missingFields);
	}

	/** Joins white space and shortens to {@link #MAX_TEXT} characters without splitting a character in two. */
	public static String cut(String text) {
		return cut(text, MAX_TEXT);
	}

	private static String cut(String text, int longest) {
		String plain = plain(text);
		if (plain.length() <= longest) {
			return plain;
		}
		return plain.substring(0, Character.isHighSurrogate(plain.charAt(longest - 1)) ? longest - 1 : longest);
	}

	private static String plain(String text) {
		return text.replaceAll("[\\s\\p{Z}\\p{Cc}]+", " ").strip();
	}

	/** Without content, so that a record in a log line reveals nothing. */
	@Override
	public String toString() {
		return "EvidenceRecord[" + sourceType + "]";
	}

}
