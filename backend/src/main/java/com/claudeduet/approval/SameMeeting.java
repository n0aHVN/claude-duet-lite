package com.claudeduet.approval;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.claudeduet.approval.EventValues.Overlap;
import com.claudeduet.approval.EventsDraft.Moved;
import com.claudeduet.common.TitleWords;

/** Whether a proposed event is in the calendar already, or only at the same time as another one (FR-035). */
public final class SameMeeting {

	private SameMeeting() {
	}

	/** Same day and same title, or same start and a word in common that says which meeting it is. */
	public static boolean is(String title, LocalDateTime start, String otherTitle, LocalDateTime otherStart) {
		return (start.toLocalDate().equals(otherStart.toLocalDate()) && sameTitle(title, otherTitle))
				|| (start.equals(otherStart) && similarTitle(title, otherTitle));
	}

	public static boolean sameTitle(String title, String other) {
		return normal(title).equals(normal(other));
	}

	/** The same title, or a word in common that says which meeting it is. */
	public static boolean similarTitle(String title, String other) {
		return sameTitle(title, other) || !Collections.disjoint(TitleWords.of(normal(title)), TitleWords.of(normal(other)));
	}

	public static boolean isIn(List<Busy> events, EventValues proposed) {
		return events.stream().anyMatch(event -> is(proposed.title(), proposed.start(), event.title(), event.start()));
	}

	/** An event does not overlap with itself. {@code moved} is null for a new one. */
	public static List<Overlap> overlaps(List<Busy> events, LocalDateTime start, LocalDateTime end, Moved moved) {
		return overlaps(events.stream().filter(event -> moved == null || !event.id().equals(moved.eventId())).toList(), start, end);
	}

	/** Events of whole days, such as a birthday, do not count. */
	public static List<Overlap> overlaps(List<Busy> events, LocalDateTime start, LocalDateTime end) {
		return events.stream()
			.filter(event -> !event.allDay() && event.start().isBefore(end) && event.end().isAfter(start))
			.map(event -> new Overlap(event.title(), event.start(), event.end()))
			.toList();
	}

	/** Vietnamese letters can be written in two ways that look the same. */
	private static String normal(String title) {
		return Normalizer.normalize(title, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

}
