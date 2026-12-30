package com.claudeduet.workflows;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.approval.EventRules;
import com.claudeduet.approval.EventValues;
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

import static com.claudeduet.workflows.MeetingReader.NONE;

/**
 * Lets the model read the events that the user describes in the chat. It gets only words that the user typed. Code keeps
 * a value only when its words stand there. Contract: specs/005-approval-send-reply/contracts/own-event.md
 */
@Component
class OwnEventReader {

	/** A correction that names no waiting event. */
	static final String UNCLEAR = "unclear";

	private static final int MAX_EVENTS = 10;

	/** Days in the table for the model. */
	private static final int DAYS = 21;

	/** A weekday without anything that could move it to another week. */
	private static final Map<DayOfWeek, Pattern> LONE_WEEKDAYS = Map.of(DayOfWeek.MONDAY, lone("mon(day)?|thứ (hai|2)"),
			DayOfWeek.TUESDAY, lone("tue(s|sday)?|thứ (ba|3)"), DayOfWeek.WEDNESDAY, lone("wed(nesday)?|thứ (tư|4)"),
			DayOfWeek.THURSDAY, lone("thu(rs|rsday)?|thứ (năm|5)"), DayOfWeek.FRIDAY, lone("fri(day)?|thứ (sáu|6)"),
			DayOfWeek.SATURDAY, lone("sat(urday)?|thứ (bảy|7)"), DayOfWeek.SUNDAY, lone("sun(day)?|chủ nhật"));

	enum Kind {

		SINGLE, REPEATED, ALL_DAY

	}

	/** An event on a card that waits for the user. They typed all of its values, or code worked them out. */
	record Waiting(String label, EventValues values) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Waiting[" + label + "]";
		}

	}

	/** What the user wrote: {@code earlier} are the messages that the newest one completes, oldest first. */
	record Typed(List<String> earlier, String request) {

		@Override
		public String toString() {
			return "Typed[" + earlier.size() + "]";
		}

	}

	/**
	 * An event after the check. {@code changes} is the label of the waiting event, {@link #UNCLEAR}, or null for a new
	 * event. A missing value is null; for a correction it stays as it was. {@code unsure}: the model gave a day or a time
	 * that the user did not write.
	 */
	record Described(String changes, String title, LocalDate date, LocalTime start, LocalTime end, String location, Kind kind,
			boolean unsure) {

		@Override
		public String toString() {
			return "Described[" + changes + ", " + kind + "]";
		}

	}

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Event(String changes, String title, String date, String dateWords, String weekday, String start, String end,
			String timeWords, String location, Kind kind) {
	}

	record Answer(List<Event> events) {
	}

	private final CheckedCall<Answer> call;

	OwnEventReader(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("own-event-reading", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	private static Pattern lone(String names) {
		return Pattern.compile("((on|to|this|coming|vào|sang|ngày|sáng|trưa|chiều|tối) )*(" + names
				+ ")( (morning|noon|afternoon|evening|night|này))*");
	}

	/** Empty when the model twice gave a wrong answer. */
	Optional<List<Described>> read(Typed typed, List<Waiting> waiting, Instant now, ZoneId zone, ModelCallListener listener,
			RunBudget budget) {
		LocalDate today = now.atZone(zone).toLocalDate();
		Map<String, EventValues> byLabel = waiting.stream().collect(Collectors.toMap(Waiting::label, Waiting::values));
		Map<String, String> values = Map.of("now", UserClock.describe(now, zone), "days",
				MeetingReader.table(Stream.iterate(today, day -> day.plusDays(1)).limit(DAYS), today), "waiting", forModel(waiting),
				"earlier", earlier(typed.earlier()), "request", typed.request());
		return Optional.ofNullable(call.run(values, answer -> check(answer, byLabel.keySet()), listener, budget).value())
			.map(answer -> answer.events()
				.stream()
				.map(event -> described(event, byLabel.get(event.changes()), typed, today))
				.toList());
	}

	private static String earlier(List<String> messages) {
		return messages.isEmpty() ? NONE
				: messages.stream().map(message -> "- " + message.strip().replaceAll("\\R", "\n  ")).collect(Collectors.joining("\n"));
	}

	private static String forModel(List<Waiting> waiting) {
		if (waiting.isEmpty()) {
			return NONE;
		}
		ArrayNode list = JsonMapper.shared().createArrayNode();
		for (Waiting one : waiting) {
			ObjectNode entry = list.addObject();
			entry.put("label", one.label());
			entry.put("title", one.values().title());
			entry.put("start", one.values().start().getDayOfWeek() + " " + MeetingReader.MINUTE.format(one.values().start()));
			entry.put("end", MeetingReader.MINUTE.format(one.values().end()));
			entry.put("location", one.values().location().isEmpty() ? NONE : one.values().location());
		}
		return list.toPrettyString();
	}

	private static List<String> check(Answer answer, Set<String> labels) {
		List<String> errors = new ArrayList<>();
		if (answer.events().size() > MAX_EVENTS) {
			errors.add("events may hold at most " + MAX_EVENTS + " entries");
		}
		List<String> changed = answer.events().stream().map(Event::changes).filter(labels::contains).toList();
		if (changed.stream().distinct().count() < changed.size()) {
			errors.add("changes may name each waiting event only once");
		}
		for (Event event : answer.events()) {
			if (!labels.contains(event.changes()) && !List.of(NONE, UNCLEAR).contains(event.changes())) {
				errors.add("changes must be the label of a waiting event, none or unclear");
			}
			if (MeetingReader.wrong(event.date(), EventRules.date(event.date()))) {
				errors.add("date must be a real day as YYYY-MM-DD, or none");
			}
			if (MeetingReader.wrong(event.start(), EventRules.timeOfDay(event.start()))
					|| MeetingReader.wrong(event.end(), EventRules.timeOfDay(event.end()))) {
				errors.add("start and end must be a time as HH:MM, or none");
			}
		}
		return errors.stream().distinct().toList();
	}

	/** {@code old} is the waiting event that is corrected, or null. */
	private static Described described(Event event, EventValues old, Typed typed, LocalDate today) {
		String text = MeetingReader.normal(String.join("\n", typed.earlier()) + "\n" + typed.request());
		LocalDate givenDate = other(EventRules.date(event.date()), old, values -> values.start().toLocalDate());
		LocalTime givenStart = other(EventRules.timeOfDay(event.start()), old, values -> values.start().toLocalTime());
		LocalTime givenEnd = EventRules.timeOfDay(event.end());
		LocalDate date = date(event, givenDate, text, today);
		boolean timed = MeetingReader.stands(event.timeWords(), text);
		LocalTime end = timed ? givenEnd : null;
		if (end != null && old != null && end.equals(old.end().toLocalTime())
				&& !end.isAfter((givenStart != null) ? givenStart : old.start().toLocalTime())) {
			// The model repeated the old end, but the start moved past it
			end = null;
		}
		String location = MeetingReader.line(event.location());
		return new Described(NONE.equals(event.changes()) ? null : event.changes(), title(event.title(), text), date,
				timed ? givenStart : null, end,
				(MeetingReader.stands(location, text) && location.length() <= EventRules.MAX_LOCATION) ? location : null, event.kind(),
				(givenDate != null && date == null) || (givenStart != null && !timed));
	}

	/** Null when the model only repeats the value that the waiting event has. */
	private static <T> T other(T given, EventValues old, Function<EventValues, T> value) {
		return (old != null && value.apply(old).equals(given)) ? null : given;
	}

	/** Code counts "today", "tomorrow" and a weekday alone itself, because small models often count them wrong. */
	private static LocalDate date(Event event, LocalDate given, String text, LocalDate today) {
		if (!MeetingReader.stands(event.dateWords(), text)) {
			return null;
		}
		String words = MeetingReader.normal(event.dateWords());
		boolean isTomorrow = MeetingReader.TOMORROW.matcher(words).find();
		if (isTomorrow != MeetingReader.TODAY.matcher(words).find()) {
			return today.plusDays(isTomorrow ? 1 : 0);
		}
		Optional<DayOfWeek> weekday = LONE_WEEKDAYS.entrySet()
			.stream()
			.filter(entry -> entry.getValue().matcher(words).matches())
			.map(Map.Entry::getKey)
			.findFirst();
		if (weekday.isPresent()) {
			return today.with(TemporalAdjusters.next(weekday.get()));
		}
		return (given != null && EventRules.fits(given, MeetingReader.weekday(event.weekday()))) ? given : null;
	}

	/** Without words that the user did not write. Null when none is left. */
	private static String title(String given, String text) {
		String line = MeetingReader.line(given);
		Set<String> typed = TitleWords.all(text).collect(Collectors.toSet());
		String title = line.equalsIgnoreCase(NONE) ? "" : Stream.of(line.split("\\s+"))
			.filter(word -> TitleWords.all(MeetingReader.normal(word)).allMatch(typed::contains))
			.collect(Collectors.joining(" "));
		if (TitleWords.all(title).findAny().isEmpty()) {
			return null;
		}
		int first = title.offsetByCodePoints(0, 1);
		String named = title.substring(0, first).toUpperCase(Locale.ROOT) + title.substring(first);
		return named.substring(0, Math.min(EventRules.MAX_TITLE, named.length()));
	}

}
