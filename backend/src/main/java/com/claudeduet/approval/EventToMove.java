package com.claudeduet.approval;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.claudeduet.common.TitleWords;
import org.springframework.stereotype.Component;

/**
 * Finds the event of the calendar that an email moves. Only code decides, by title and old time, and only one event that
 * fits counts. See specs/005-approval-send-reply/research.md, R22.
 */
@Component
public class EventToMove {

	/** Every word is one search. A title rarely has more words that say which meeting it is. */
	private static final int MAX_SEARCHES = 5;

	/** Such as 21:00, 21h, 9 pm or 9 giờ. A number alone could be a day. */
	private static final Pattern TIME = Pattern.compile("(?<![\\d:/.-])(\\d{1,2})(?:(?::|h)(\\d{2})|\\s?(?:h|giờ)\\b)?\\s?(am|pm)?(?![\\d:/])",
			Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

	private static final Pattern DAY = Pattern.compile("(?<!\\d)(\\d{1,2})/(\\d{1,2})(?!\\d)");

	private static final Map<DayOfWeek, String> VIETNAMESE = Map.of(DayOfWeek.MONDAY, "thứ hai", DayOfWeek.TUESDAY, "thứ ba",
			DayOfWeek.WEDNESDAY, "thứ tư", DayOfWeek.THURSDAY, "thứ năm", DayOfWeek.FRIDAY, "thứ sáu", DayOfWeek.SATURDAY,
			"thứ bảy", DayOfWeek.SUNDAY, "chủ nhật");

	public enum Kind {

		/** No event fits, so the meeting is a new one. */
		NONE,
		/** This one may be moved. */
		ONE,
		/** The user has to say which one. */
		SEVERAL,
		/** An event has the new time already. */
		ALREADY_MOVED,
		/** One fits, but it has guests, or belongs to someone else, or is repeated, all day or over. */
		NOT_MOVABLE,
		/** The calendar gave no complete answer. */
		UNREADABLE

	}

	/** What the email says about the meeting. {@code oldDate} and {@code oldStart} can be null. */
	public record Wanted(String title, LocalDate oldDate, LocalTime oldStart, LocalDateTime newStart) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Wanted[]";
		}

	}

	/** {@code event} and {@code title} are only for {@code ONE} and {@code NOT_MOVABLE}, {@code several} only for that kind. */
	public record Result(Kind kind, ExistingEvent event, String title, List<Busy> several) {

		private static Result of(Kind kind) {
			return new Result(kind, null, null, List.of());
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Result[" + kind + "]";
		}

	}

	private final EventCalendar calendar;

	public EventToMove(EventCalendar calendar) {
		this.calendar = calendar;
	}

	/**
	 * @param newDay the events of the day of the new time
	 * @param answer what the user said when several events fitted before, or null
	 */
	public Result find(UUID runId, Wanted wanted, List<Busy> newDay, String answer, LocalDateTime now) {
		if (newDay.stream()
			.anyMatch(event -> event.start().equals(wanted.newStart()) && SameMeeting.similarTitle(wanted.title(), event.title()))) {
			return Result.of(Kind.ALREADY_MOVED);
		}
		if (wanted.oldDate() != null && wanted.oldDate().isBefore(now.toLocalDate())) {
			// That one is over, so the meeting takes place another time
			return Result.of(Kind.NONE);
		}
		List<Busy> events = candidates(runId, wanted, now).orElse(null);
		if (events == null) {
			return Result.of(Kind.UNREADABLE);
		}
		List<Busy> fitting = events.stream().filter(event -> fits(event, wanted)).toList();
		if (fitting.size() > 1 && answer != null) {
			fitting = named(fitting, answer);
		}
		if (fitting.isEmpty()) {
			return Result.of(Kind.NONE);
		}
		if (fitting.size() > 1) {
			return new Result(Kind.SEVERAL, null, null, fitting);
		}
		Busy only = fitting.getFirst();
		return calendar.find(runId, only.id())
			.map(event -> new Result(event.canBeMoved(now) ? Kind.ONE : Kind.NOT_MOVABLE, event, only.title(), List.of()))
			.orElse(Result.of(Kind.UNREADABLE));
	}

	/** The old day when the email names it, otherwise everything of the next year with a word of the title. */
	private Optional<List<Busy>> candidates(UUID runId, Wanted wanted, LocalDateTime now) {
		if (wanted.oldDate() != null) {
			LocalDateTime start = wanted.oldDate().atStartOfDay();
			return calendar.around(runId, start, start);
		}
		Set<String> words = TitleWords.of(wanted.title());
		Map<String, Busy> found = new LinkedHashMap<>();
		for (String word : words.isEmpty() ? List.of(wanted.title()) : words.stream().sorted().limit(MAX_SEARCHES).toList()) {
			List<Busy> events = calendar.search(runId, word, now, now.plusYears(1)).orElse(null);
			if (events == null) {
				return Optional.empty();
			}
			events.forEach(event -> found.put(event.id(), event));
		}
		return Optional.of(List.copyOf(found.values()));
	}

	private static boolean fits(Busy event, Wanted wanted) {
		return SameMeeting.similarTitle(wanted.title(), event.title())
				&& (wanted.oldDate() == null || event.start().toLocalDate().equals(wanted.oldDate()))
				&& (wanted.oldStart() == null || event.start().toLocalTime().equals(wanted.oldStart()));
	}

	/** Those with most of what the user named. All when the answer names nothing of them. */
	private static List<Busy> named(List<Busy> events, String answer) {
		int most = events.stream().mapToInt(event -> hits(event.start(), answer)).max().orElse(0);
		return events.stream().filter(event -> hits(event.start(), answer) == most).toList();
	}

	private static int hits(LocalDateTime start, String answer) {
		return (namesDay(start.toLocalDate(), answer) ? 1 : 0) + (namesTime(start.toLocalTime(), answer) ? 1 : 0);
	}

	private static boolean namesDay(LocalDate day, String answer) {
		if (answer.contains(day.toString())) {
			return true;
		}
		Matcher numbers = DAY.matcher(answer);
		while (numbers.find()) {
			if (Integer.parseInt(numbers.group(1)) == day.getDayOfMonth() && Integer.parseInt(numbers.group(2)) == day.getMonthValue()) {
				return true;
			}
		}
		String text = answer.toLowerCase(Locale.ROOT);
		List<String> words = new ArrayList<>(TitleWords.all(answer).toList());
		return text.contains(VIETNAMESE.get(day.getDayOfWeek())) || Stream.of(TextStyle.FULL, TextStyle.SHORT)
			.map(style -> day.getDayOfWeek().getDisplayName(style, Locale.ENGLISH).toLowerCase(Locale.ROOT))
			.anyMatch(words::contains);
	}

	private static boolean namesTime(LocalTime time, String answer) {
		Matcher times = TIME.matcher(answer);
		while (times.find()) {
			String text = times.group();
			String half = times.group(3);
			if (text.strip().matches("\\d+")) {
				continue;
			}
			int hour = Integer.parseInt(times.group(1));
			int minute = (times.group(2) != null) ? Integer.parseInt(times.group(2)) : 0;
			if (half != null) {
				hour = hour % 12 + (half.equalsIgnoreCase("pm") ? 12 : 0);
			}
			if (hour == time.getHour() && minute == time.getMinute()) {
				return true;
			}
		}
		return false;
	}

}
