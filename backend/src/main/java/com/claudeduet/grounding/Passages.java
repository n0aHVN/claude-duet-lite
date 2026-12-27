package com.claudeduet.grounding;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the words that a model copied from an email. Code looks for them, because a model counts characters wrong. It
 * proves that the words exist, not that they mean what the answer says.
 */
public final class Passages {

	private static final String SPACE = "[\\s\\p{Z}\\p{Cc}]+";

	/** Signs that a model puts around a quote. */
	private static final String AROUND = "^[\\s\"'\u201C\u201D\u2018\u2019.\u2026]+|[\\s\"'\u201C\u201D\u2018\u2019.\u2026]+$";

	/** Where the words are. {@code length} is more than 0. */
	public record Passage(int start, int length) {
	}

	private Passages() {
	}

	/**
	 * The first place of {@code quote} in {@code text}. White space, upper case and the form of quotation marks do not
	 * matter.
	 */
	public static Optional<Passage> find(String quote, String text) {
		String words = quote.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replaceAll(AROUND, "");
		if (words.isEmpty()) {
			return Optional.empty();
		}
		StringBuilder pattern = new StringBuilder();
		for (String word : words.split(SPACE)) {
			pattern.append(pattern.isEmpty() ? "" : SPACE).append(Pattern.quote(straight(word)));
		}
		// The replaced signs have the same length, so the place is the same in the original text
		Matcher found = Pattern.compile(pattern.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
			.matcher(straight(text));
		return found.find() ? Optional.of(new Passage(found.start(), found.end() - found.start())) : Optional.empty();
	}

	private static String straight(String text) {
		return text.replace('\u2018', '\'').replace('\u2019', '\'').replace('\u201C', '"').replace('\u201D', '"');
	}

}
