package com.claudeduet.llm;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.claudeduet.llm.EmailAnalysis.Meeting;

import static com.claudeduet.llm.EmailAnalysis.UNKNOWN;

/** Business rules for the record of one email. The schema has already been checked. */
final class EmailRules {

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd")
		.withResolverStyle(ResolverStyle.STRICT);

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
		.withResolverStyle(ResolverStyle.STRICT);

	private EmailRules() {
	}

	/** Returns the broken rules. */
	static List<String> check(EmailAnalysis analysis, Email email) {
		return analysis.status().equals("ok") ? checkFindings(analysis, email) : checkNothingFound(analysis);
	}

	private static List<String> checkNothingFound(EmailAnalysis analysis) {
		boolean empty = Stream
			.of(analysis.evidenceQuote(), analysis.reason(), analysis.priority(), analysis.summary(), analysis.action())
			.allMatch(UNKNOWN::equals);
		return (empty && isEmpty(analysis.meeting())) ? List.of()
				: List.of("status is cannot_extract, so every other value must be unknown and announced must be false");
	}

	private static List<String> checkFindings(EmailAnalysis analysis, Email email) {
		List<String> errors = new ArrayList<>();
		requireText("reason", analysis.reason(), errors);
		requireText("priority", analysis.priority(), errors);
		requireText("summary", analysis.summary(), errors);
		requireText("action", analysis.action(), errors);
		if (!occursIn(analysis.evidenceQuote(), email)) {
			errors.add("evidence_quote is not an exact quote from the subject or body");
		}
		Meeting meeting = analysis.meeting();
		if (meeting.announced()) {
			checkMeeting(meeting, errors);
		}
		else if (!isEmpty(meeting)) {
			errors.add("meeting.announced is false, so the other meeting fields must be unknown");
		}
		return errors;
	}

	private static void checkMeeting(Meeting meeting, List<String> errors) {
		requireNotBlank("meeting.title", meeting.title(), errors);
		if (isKnown(meeting.date())) {
			try {
				LocalDate.parse(meeting.date(), DATE);
			}
			catch (DateTimeException ex) {
				errors.add("meeting.date is not a real date in the form YYYY-MM-DD");
			}
		}
		LocalTime start = time("meeting.start_time", meeting.startTime(), errors);
		LocalTime end = time("meeting.end_time", meeting.endTime(), errors);
		if (start != null && end != null && !end.isAfter(start)) {
			errors.add("meeting.end_time must be after meeting.start_time");
		}
		if (isKnown(meeting.timeZone())) {
			if (!ZoneId.getAvailableZoneIds().contains(meeting.timeZone())) {
				errors.add("meeting.time_zone is not a known IANA time zone");
			}
		}
		else if (isKnown(meeting.startTime()) || isKnown(meeting.endTime())) {
			errors.add("meeting.time_zone must be given when the meeting has a time");
		}
	}

	private static LocalTime time(String field, String value, List<String> errors) {
		if (!isKnown(value)) {
			return null;
		}
		try {
			return LocalTime.parse(value, TIME);
		}
		catch (DateTimeException ex) {
			errors.add(field + " is not a real time in the form HH:MM");
			return null;
		}
	}

	private static void requireText(String field, String value, List<String> errors) {
		requireNotBlank(field, value, errors);
		if (!isKnown(value)) {
			errors.add(field + " cannot be unknown when status is ok");
		}
	}

	private static void requireNotBlank(String field, String value, List<String> errors) {
		if (value.isBlank()) {
			errors.add(field + " is empty");
		}
	}

	/** Ignores differences in line breaks and Unicode form. The model sees escaped text, so it may quote that. */
	private static boolean occursIn(String quote, Email email) {
		String wanted = normalize(quote);
		return !wanted.isEmpty() && Stream.of(email.subject(), email.body())
			.map(EmailRules::normalize)
			.anyMatch(text -> text.contains(wanted) || text.contains(PromptTemplate.unescape(wanted)));
	}

	private static String normalize(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFC).replaceAll("\\s+", " ").strip();
	}

	private static boolean isEmpty(Meeting meeting) {
		return !meeting.announced()
				&& Stream.of(meeting.title(), meeting.date(), meeting.startTime(), meeting.endTime(), meeting.timeZone())
					.allMatch(UNKNOWN::equals);
	}

	private static boolean isKnown(String value) {
		return !UNKNOWN.equals(value);
	}

}
