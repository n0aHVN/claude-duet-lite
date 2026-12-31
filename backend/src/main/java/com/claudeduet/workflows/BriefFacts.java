package com.claudeduet.workflows;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * What code knows for sure before a model is asked: the period, the meetings in order with clashes and those that are
 * over, and the emails. The model gets labels such as M1 and E1 instead of IDs.
 */
public final class BriefFacts {

	/** Characters of an email that a model gets. */
	static final int MAX_TEXT = 1500;

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	record Period(ZonedDateTime from, ZonedDateTime to) {
	}

	/**
	 * {@code start} and {@code end} are null when the calendar has none, and for whole days.
	 * @param clashes labels of the meetings at the same time
	 */
	record Meeting(String label, String id, String title, boolean allDay, ZonedDateTime start, ZonedDateTime end,
			boolean over, List<String> clashes) {

		/** Null when the event has no such time. A time on another day than {@code today} has its date. */
		String startText(LocalDate today) {
			return text(start, today);
		}

		String endText(LocalDate today) {
			return text(end, today);
		}

		private static String text(ZonedDateTime time, LocalDate today) {
			return (time == null) ? null : (time.toLocalDate().equals(today) ? TIME : DAY_AND_TIME).format(time);
		}

	}

	/**
	 * @param text the whole text that was read, or only the preview when the email could not be opened
	 * @param ranking null until the email is ranked
	 */
	public record Mail(String label, String id, String sender, String subject, String date, String text, boolean opened,
			Ranking ranking) {

		/** The Gmail ID. */
		public String messageId() {
			return id.substring(id.indexOf(':') + 1);
		}

		/** What the model gets, and what a quote must come from. */
		String shownText() {
			return text.substring(0, Math.min(text.length(), MAX_TEXT));
		}

		Mail with(Ranking given) {
			return new Mail(label, id, sender, subject, date, text, opened, given);
		}

	}

	private BriefFacts() {
	}

	/** From noon of the day before until now. */
	static Period emails(Instant now, ZoneId zone) {
		ZonedDateTime end = now.atZone(zone);
		return new Period(end.toLocalDate().minusDays(1).atTime(LocalTime.NOON).atZone(zone), end);
	}

	/** The whole day of {@code now}. */
	static Period today(Instant now, ZoneId zone) {
		LocalDate day = now.atZone(zone).toLocalDate();
		return new Period(day.atStartOfDay(zone), day.plusDays(1).atStartOfDay(zone));
	}

	/** Whole days first, then by start. {@code content} is the content of a tool result without an error. */
	static List<Meeting> meetings(JsonNode content, Instant now, ZoneId zone) {
		List<Meeting> found = new ArrayList<>();
		for (JsonNode record : content.path("records")) {
			JsonNode event = record.path("metadata");
			boolean allDay = event.path("all_day").asBoolean();
			ZonedDateTime start = allDay ? null : time(event.path("start").asString(""), zone);
			ZonedDateTime end = allDay ? null : time(event.path("end").asString(""), zone);
			found.add(new Meeting("", record.path("source_id").asString(), event.path("title").asString(""), allDay, start, end,
					end != null && !end.toInstant().isAfter(now), List.of()));
		}
		found.sort(Comparator.comparing((Meeting meeting) -> !meeting.allDay())
			.thenComparing(Meeting::start, Comparator.nullsLast(Comparator.naturalOrder())));
		return IntStream.range(0, found.size()).mapToObj(i -> {
			Meeting meeting = found.get(i);
			List<String> clashes = IntStream.range(0, found.size())
				.filter(other -> other != i && clash(meeting, found.get(other)))
				.mapToObj(other -> "M" + (other + 1))
				.toList();
			return new Meeting("M" + (i + 1), meeting.id(), meeting.title(), meeting.allDay(), meeting.start(), meeting.end(),
					meeting.over(), clashes);
		}).toList();
	}

	/** A meeting without an end counts only with its start, because its length is not known. */
	private static boolean clash(Meeting one, Meeting other) {
		return one.start() != null && other.start() != null && one.start().isBefore(lastMoment(other))
				&& other.start().isBefore(lastMoment(one));
	}

	private static ZonedDateTime lastMoment(Meeting meeting) {
		return (meeting.end() != null) ? meeting.end() : meeting.start().plusSeconds(1);
	}

	private static ZonedDateTime time(String text, ZoneId zone) {
		try {
			return OffsetDateTime.parse(text).atZoneSameInstant(zone);
		}
		catch (DateTimeException ex) {
			return null;
		}
	}

	/** JSON, so that text inside a title cannot look like another meeting. */
	static String forModel(List<Meeting> meetings, LocalDate today) {
		ArrayNode list = JsonMapper.shared().createArrayNode();
		for (Meeting meeting : meetings) {
			ObjectNode entry = list.addObject();
			entry.put("label", meeting.label());
			entry.put("title", meeting.title());
			if (meeting.allDay()) {
				entry.put("all_day", true);
			}
			else {
				entry.put("start", unknown(meeting.startText(today)));
				entry.put("end", unknown(meeting.endText(today)));
			}
			entry.put("over", meeting.over());
			entry.set("clashes_with", JsonMapper.shared().valueToTree(meeting.clashes()));
		}
		return list.toPrettyString();
	}

	private static String unknown(String text) {
		return (text != null) ? text : "unknown";
	}

	/** With the ranking of those that have one. */
	public static String forModel(List<Mail> emails, ZoneId zone) {
		ArrayNode list = JsonMapper.shared().createArrayNode();
		for (Mail email : emails) {
			ObjectNode entry = list.addObject();
			entry.put("label", email.label());
			entry.put("sender", unknown(email.sender()));
			entry.put("subject", unknown(email.subject()));
			ZonedDateTime date = (email.date() != null) ? time(email.date(), zone) : null;
			entry.put("date", (date != null) ? DAY_AND_TIME.format(date) : "unknown");
			if (email.ranking() != null) {
				entry.setAll(Map.of("priority", entry.stringNode(email.ranking().priority().name().toLowerCase()), "reason",
						entry.stringNode(email.ranking().reason())));
			}
			entry.put("text", email.shownText());
			entry.put("text_is_cut", !email.opened() || email.text().length() > MAX_TEXT);
		}
		return list.toPrettyString();
	}

}
