package com.claudeduet.common;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The words of a meeting title that say which meeting it is. */
public final class TitleWords {

	private static final Pattern NO_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

	/** Words of a title that many meetings share. */
	private static final Set<String> COMMON = Set.of("meeting", "meet", "call", "sync", "review", "demo", "session", "event",
			"weekly", "daily", "monthly", "team", "with", "the", "and", "for", "about", "họp", "cuộc", "buổi", "lịch", "gặp", "với",
			"về", "và", "của", "tuần", "tháng", "ngày", "hàng", "nhóm");

	private TitleWords() {
	}

	/** All words, in small letters. */
	public static Stream<String> all(String text) {
		return NO_WORD.splitAsStream(text.toLowerCase(Locale.ROOT)).filter(word -> !word.isEmpty());
	}

	/** Without words that many meetings share, single letters and numbers. Can be empty, such as for "Weekly review". */
	public static Set<String> of(String title) {
		return all(title).filter(word -> word.length() > 1 && !COMMON.contains(word) && !word.chars().allMatch(Character::isDigit))
			.collect(Collectors.toSet());
	}

}
