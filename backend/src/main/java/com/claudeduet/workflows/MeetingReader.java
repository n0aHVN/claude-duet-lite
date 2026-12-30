package com.claudeduet.workflows;

import java.text.Normalizer;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.approval.EventRules;
import com.claudeduet.common.TitleWords;
import com.claudeduet.common.UserClock;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Lets the model find the meetings of some emails. Code keeps a value only when its words stand in the email or in what
 * the user wrote. Contract: specs/005-approval-send-reply/contracts/meeting-reading.md
 */
@Component
class MeetingReader {

	static final String NONE = "none";

	private static final int MAX_MEETINGS = 10;

	/** Days in the table for the model. */
	private static final int DAYS = 21;

	/** "The day after tomorrow" is another day. */
	static final Pattern TOMORROW = Pattern.compile("(?<!after )\\btomorrow\\b|\\b(ngày|sáng|trưa|chiều|tối) mai\\b",
			Pattern.UNICODE_CHARACTER_CLASS);

	static final Pattern TODAY = Pattern.compile("\\b(today|tonight|hôm nay|sáng nay|trưa nay|chiều nay|tối nay)\\b",
			Pattern.UNICODE_CHARACTER_CLASS);

	static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	enum Change {

		NEW, MOVED, CANCELLED

	}

	/** One email, or a message of the user in the chat, which has no {@code messageId}. {@code sentAt} is null when it has no date. */
	record Source(String label, String messageId, String sender, String subject, Instant sentAt, String text) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Source[" + label + "]";
		}

	}

	/** What the user wrote. {@code question} is what the app asked before it, or "none". */
	record Asked(String question, String request) {

		/** For the brief, where nobody asks for a certain meeting. */
		static final Asked NOTHING = new Asked(NONE, NONE);

		@Override
		public String toString() {
			return "Asked[]";
		}

	}

	/**
	 * A meeting after the check. {@code date} and {@code start} are null when they are missing or unclear, {@code end} when
	 * no end is named, {@code location} when there is none. {@code otherZone}: the start is unclear for this reason.
	 */
	record Found(Source email, String title, LocalDate date, LocalTime start, LocalTime end, boolean otherZone, String location,
			Change change, LocalDate oldDate, LocalTime oldStart) {

		/** With the time that its event has in the calendar. */
		Found movedFrom(LocalDateTime old) {
			return new Found(email, title, date, start, end, otherZone, location, change, old.toLocalDate(), old.toLocalTime());
		}

		@Override
		public String toString() {
			return "Found[" + change + "]";
		}

	}

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Meeting(String email, String title, String date, String dateWords, String weekday, String start, String end,
			String timeWords, boolean otherZone, String location, Change change, String oldDate, String oldStart) {
	}

	record Answer(List<Meeting> meetings) {
	}

	private final CheckedCall<Answer> call;

	MeetingReader(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("meeting-reading", "v2");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	/** Empty when the model twice gave a wrong answer. */
	Optional<List<Found>> read(List<Source> emails, Asked asked, Instant now, ZoneId zone, ModelCallListener listener,
			RunBudget budget) {
		Map<String, String> values = Map.of("now", UserClock.describe(now, zone), "days", days(emails, now, zone), "emails",
				forModel(emails, zone), "question", asked.question(), "request", asked.request());
		Map<String, Source> byLabel = emails.stream().collect(Collectors.toMap(Source::label, email -> email));
		return Optional.ofNullable(call.run(values, answer -> check(answer, byLabel.keySet()), listener, budget).value())
			.map(answer -> answer.meetings()
				.stream()
				.map(meeting -> found(meeting, byLabel.get(meeting.email()), asked, now, zone))
				.filter(Objects::nonNull)
				.toList());
	}

	/** From the day of the oldest email, and from today, because an answer of the user counts from today. */
	private static String days(List<Source> emails, Instant now, ZoneId zone) {
		LocalDate today = now.atZone(zone).toLocalDate();
		LocalDate oldest = emails.stream()
			.map(Source::sentAt)
			.filter(Objects::nonNull)
			.map(sent -> sent.atZone(zone).toLocalDate())
			.min(LocalDate::compareTo)
			.orElse(today);
		Set<LocalDate> days = new TreeSet<>();
		for (int i = 0; i < DAYS; i++) {
			days.add(oldest.plusDays(i));
			days.add(today.plusDays(i));
		}
		return table(days.stream(), today);
	}

	static String table(Stream<LocalDate> days, LocalDate today) {
		return days.map(day -> day + " " + day.getDayOfWeek() + (day.equals(today) ? " (today)" : ""))
			.collect(Collectors.joining("\n"));
	}

	/** JSON, so that text inside an email cannot look like another email. */
	private static String forModel(List<Source> emails, ZoneId zone) {
		ArrayNode list = JsonMapper.shared().createArrayNode();
		for (Source email : emails) {
			ObjectNode entry = list.addObject();
			entry.put("label", email.label());
			entry.put("sender", known(email.sender()));
			entry.put("subject", known(email.subject()));
			entry.put("sent", (email.sentAt() == null) ? "unknown"
					: email.sentAt().atZone(zone).getDayOfWeek() + " " + MINUTE.format(email.sentAt().atZone(zone)));
			entry.put("text", email.text());
		}
		return list.toPrettyString();
	}

	private static String known(String text) {
		return (text != null) ? text : "unknown";
	}

	private static List<String> check(Answer answer, Set<String> labels) {
		List<String> errors = new ArrayList<>();
		if (answer.meetings().size() > MAX_MEETINGS) {
			errors.add("meetings may hold at most " + MAX_MEETINGS + " entries");
		}
		for (Meeting meeting : answer.meetings()) {
			if (!labels.contains(meeting.email())) {
				errors.add("email must be one of the given labels");
			}
			if (wrong(meeting.date(), EventRules.date(meeting.date())) || wrong(meeting.oldDate(), EventRules.date(meeting.oldDate()))) {
				errors.add("date and old_date must be a real day as YYYY-MM-DD, or none");
			}
			if (wrong(meeting.start(), EventRules.timeOfDay(meeting.start())) || wrong(meeting.end(), EventRules.timeOfDay(meeting.end()))
					|| wrong(meeting.oldStart(), EventRules.timeOfDay(meeting.oldStart()))) {
				errors.add("start, end and old_start must be a time as HH:MM, or none");
			}
		}
		return errors.stream().distinct().toList();
	}

	static boolean wrong(String text, Object value) {
		return value == null && !NONE.equals(text);
	}

	/** Null when the meeting has no name that the email gives. */
	private static Found found(Meeting meeting, Source email, Asked asked, Instant now, ZoneId zone) {
		String said = normal(asked.question() + "\n" + asked.request());
		String text = normal(known(email.sender()) + "\n" + known(email.subject()) + "\n" + email.text()) + "\n" + said;
		String title = title(meeting.title(), email, text);
		if (title == null) {
			return null;
		}
		LocalDate date = date(meeting, email, asked, now, zone);
		if (date != null && (!stands(meeting.dateWords(), text) || !EventRules.fits(date, weekday(meeting.weekday())))) {
			date = null;
		}
		LocalTime start = stands(meeting.timeWords(), text) ? EventRules.timeOfDay(meeting.start()) : null;
		// A time that the user typed is in their own zone
		boolean otherZone = start != null && meeting.otherZone() && !stands(meeting.timeWords(), normal(asked.request()));
		if (otherZone) {
			start = null;
		}
		String location = line(meeting.location());
		return new Found(email, title, date, start, (start != null) ? EventRules.timeOfDay(meeting.end()) : null, otherZone,
				(stands(location, text) && location.length() <= EventRules.MAX_LOCATION) ? location : null, meeting.change(),
				EventRules.date(meeting.oldDate()), EventRules.timeOfDay(meeting.oldStart()));
	}

	/**
	 * Code counts "today" and "tomorrow" itself, because the model sometimes takes a wrong day: from now in a message of the
	 * user, otherwise from the day on which the email was sent.
	 */
	private static LocalDate date(Meeting meeting, Source email, Asked asked, Instant now, ZoneId zone) {
		LocalDate given = EventRules.date(meeting.date());
		String words = normal(meeting.dateWords());
		boolean tomorrow = TOMORROW.matcher(words).find();
		Instant from = stands(words, normal(asked.request())) ? now : email.sentAt();
		if (given == null || from == null || tomorrow == TODAY.matcher(words).find()) {
			return given;
		}
		return from.atZone(zone).toLocalDate().plusDays(tomorrow ? 1 : 0);
	}

	/** The subject when the model made up a word. */
	private static String title(String given, Source email, String text) {
		Set<String> words = TitleWords.all(text).collect(Collectors.toCollection(HashSet::new));
		String title = line(given);
		if (title.isEmpty() || title.equalsIgnoreCase(NONE) || !TitleWords.all(normal(title)).allMatch(words::contains)) {
			title = (email.subject() != null) ? line(email.subject()).replaceFirst("(?i)^((re|fwd?):\\s*)+", "") : "";
		}
		return title.isEmpty() ? null : title.substring(0, Math.min(EventRules.MAX_TITLE, title.length()));
	}

	static DayOfWeek weekday(String name) {
		return NONE.equals(name) ? null : DayOfWeek.valueOf(name);
	}

	static boolean stands(String words, String text) {
		String searched = normal(words);
		return !searched.isEmpty() && !searched.equals(NONE) && text.contains(searched);
	}

	static String line(String text) {
		return text.replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ").strip();
	}

	/** Small letters and single spaces. Vietnamese letters can be written in two ways that look the same. */
	static String normal(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFC).replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
	}

}
