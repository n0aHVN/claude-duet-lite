package com.claudeduet.connectors.gmail;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;

/**
 * What to search for. Every field except {@code from} is optional. Gmail has a search language, so every word is put in
 * quotes: an operator that somebody types into a field is then plain text.
 */
public record GmailQuery(String keywords, String sender, Mailbox mailbox, Instant from, Instant to, boolean unreadOnly) {

	/** Which email counts. Drafts, spam and trash never do. An email to oneself counts as sent. */
	public enum Mailbox {

		RECEIVED("-in:sent -in:drafts"), SENT("in:sent"), ALL("-in:drafts");

		private final String search;

		Mailbox(String search) {
			this.search = search;
		}

		/** The name in tools and prompts. */
		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		/** Null means received email. */
		public static Mailbox of(String id) {
			return (id == null) ? RECEIVED : Arrays.stream(values())
				.filter(mailbox -> mailbox.id().equals(id))
				.findFirst()
				.orElseThrow(() -> invalid("mailbox must be received, sent or all"));
		}

	}

	private static final Duration DEFAULT_RANGE = Duration.ofDays(7);

	private static final int MAX_KEYWORDS = 200;

	private static final int MAX_SENDER = 254;

	/** Straight and curly quotes would end the quotes that are put around a word. */
	private static final String QUOTES = "[\"\\u201C\\u201D\\u201E\\u201F\\u00AB\\u00BB\\uFF02]";

	public GmailQuery {
		check(keywords, "keywords", MAX_KEYWORDS);
		check(sender, "sender", MAX_SENDER);
		if (to != null && !from.isBefore(to)) {
			throw invalid("from must be before to");
		}
	}

	/** Any argument can be null. Without a range it searches the 7 days before {@code now}. */
	public static GmailQuery of(String keywords, String sender, Mailbox mailbox, Instant from, Instant to,
			boolean unreadOnly, Instant now) {
		Instant start = (from != null) ? from : ((to != null) ? to : now).minus(DEFAULT_RANGE);
		if (to == null && !start.isBefore(now)) {
			throw invalid("from must be in the past when to is not given");
		}
		return new GmailQuery(keywords, sender, (mailbox != null) ? mailbox : Mailbox.RECEIVED, start, to, unreadOnly);
	}

	/** The search text for Gmail. Dates are seconds, because Gmail reads a plain date in its own time zone. */
	String text() {
		List<String> parts = new ArrayList<>();
		if (keywords != null) {
			words(keywords).map(word -> '"' + word + '"').forEach(parts::add);
		}
		if (sender != null) {
			parts.add("from:\"" + String.join(" ", words(sender).toList()) + '"');
		}
		parts.add("after:" + from.getEpochSecond());
		if (to != null) {
			parts.add("before:" + to.getEpochSecond());
		}
		if (unreadOnly) {
			parts.add("is:unread");
		}
		parts.add(mailbox.search);
		parts.add("-in:spam");
		parts.add("-in:trash");
		return String.join(" ", parts);
	}

	private static Stream<String> words(String text) {
		return Stream.of(text.replaceAll(QUOTES, " ").split("[\\s\\p{Z}\\p{Cc}]+")).filter(word -> !word.isEmpty());
	}

	private static void check(String value, String name, int most) {
		if (value != null && (value.length() > most || words(value).findAny().isEmpty())) {
			throw invalid(name + " must have 1 to " + most + " characters; leave it out to search without it");
		}
	}

	private static ConnectorException invalid(String message) {
		return new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL, message);
	}

	/** Without the search text, because it can hold private words. */
	@Override
	public String toString() {
		return "GmailQuery[]";
	}

}
