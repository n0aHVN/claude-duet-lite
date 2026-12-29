package com.claudeduet.orchestrator;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.claudeduet.agent.WorkerBrief;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * What a review is about. The model only reads words and dates from the request; the days that are used follow from fixed
 * rules here.
 *
 * @param topic null when the user named none
 * @param periodNamed whether the user named the days of the emails or of the events
 * @param language {@code vi} or {@code en}
 */
record ReviewScope(String topic, Period emails, Period events, boolean periodNamed, String language) {

	static final String NONE = "none";

	private static final int DEFAULT_DAYS = 7;

	private static final int MAX_DAYS = 366;

	private static final int MAX_TOPIC = 60;

	private static final int MAX_TOPIC_WORDS = 3;

	/** {@code to} is not part of it. */
	record Period(ZonedDateTime from, ZonedDateTime to) {

		LocalDate firstDay() {
			return from.toLocalDate();
		}

		LocalDate lastDay() {
			return to.minusNanos(1).toLocalDate();
		}

	}

	/** What the model read from the request. Dates are such as 2026-12-29, or {@value ReviewScope#NONE}. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Answer(String language, String topic, String emailsFrom, String emailsTo, String eventsFrom, String eventsTo) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Answer[" + language + "]";
		}

	}

	/** Empty when {@link #of} can use the answer. */
	static List<String> errors(Answer answer, LocalDate today) {
		List<String> errors = new ArrayList<>();
		String topic = answer.topic().strip();
		if (topic.isEmpty() || topic.length() > MAX_TOPIC || topic.split("\\s+").length > MAX_TOPIC_WORDS) {
			errors.add("topic must be 1 to " + MAX_TOPIC_WORDS + " words with at most " + MAX_TOPIC + " characters, or none");
		}
		errors.addAll(errors("emails", answer.emailsFrom(), answer.emailsTo()));
		errors.addAll(errors("events", answer.eventsFrom(), answer.eventsTo()));
		if (errors.isEmpty() && !isNone(answer.emailsFrom()) && LocalDate.parse(answer.emailsFrom()).isAfter(today)) {
			errors.add("emails_from is in the future, where no emails are; use none for both when the user means only events");
		}
		return errors;
	}

	private static List<String> errors(String name, String from, String to) {
		if (isNone(from) && isNone(to)) {
			return List.of();
		}
		try {
			LocalDate first = LocalDate.parse(from);
			LocalDate last = LocalDate.parse(to);
			if (last.isBefore(first)) {
				return List.of(name + "_to is before " + name + "_from");
			}
			return (ChronoUnit.DAYS.between(first, last) >= MAX_DAYS)
					? List.of(name + "_from to " + name + "_to is longer than " + MAX_DAYS + " days") : List.of();
		}
		catch (DateTimeException ex) {
			return List.of(name + "_from and " + name + "_to must both be dates such as 2026-12-24, or both none");
		}
	}

	private static boolean isNone(String value) {
		return value.strip().equalsIgnoreCase(NONE);
	}

	/** {@code answer} has no {@link #errors}. {@code now} is in the zone of the user. */
	static ReviewScope of(Answer answer, ZonedDateTime now) {
		Period emails = isNone(answer.emailsFrom()) ? new Period(now.minusDays(DEFAULT_DAYS), now)
				: days(answer.emailsFrom(), answer.emailsTo(), now);
		if (emails.to().isAfter(now)) {
			emails = new Period(emails.from(), now);
		}
		Period events = isNone(answer.eventsFrom()) ? new Period(now, now.plusDays(DEFAULT_DAYS))
				: days(answer.eventsFrom(), answer.eventsTo(), now);
		String topic = answer.topic().strip();
		return new ReviewScope(isNone(topic) ? null : topic, emails, events,
				!isNone(answer.emailsFrom()) || !isNone(answer.eventsFrom()), answer.language());
	}

	private static Period days(String from, String to, ZonedDateTime now) {
		return new Period(LocalDate.parse(from).atStartOfDay(now.getZone()),
				LocalDate.parse(to).plusDays(1).atStartOfDay(now.getZone()));
	}

	WorkerBrief emailBrief() {
		return WorkerBrief.forEmails(topic, emails.from(), emails.to(), language);
	}

	WorkerBrief eventBrief() {
		return WorkerBrief.forEvents(topic, events.from(), events.to(), language);
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "ReviewScope[" + language + "]";
	}

}
