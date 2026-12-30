package com.claudeduet.workflows;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import com.claudeduet.approval.EventValues;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.workflows.OwnEventReader.Answer;
import com.claudeduet.workflows.OwnEventReader.Described;
import com.claudeduet.workflows.OwnEventReader.Kind;
import com.claudeduet.workflows.OwnEventReader.Typed;
import com.claudeduet.workflows.OwnEventReader.Waiting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** What code keeps of the events that a model read in a message of the user. */
class OwnEventReaderTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	/** Thursday, 10:00 in the zone of the user. */
	private static final Instant NOW = Instant.parse("2026-11-05T03:00:00Z");

	private static final LocalDate FRIDAY = LocalDate.of(2026, 11, 6);

	private static final String REQUEST = "Add lunch with Nam on Friday at 12:00 in Room 9 to my calendar";

	private static final String LUNCH = """
			{"events":[{"changes":"none","title":"lunch with Nam","date":"2026-11-06","date_words":"on Friday","weekday":"FRIDAY",
			"start":"12:00","end":"none","time_words":"at 12:00","location":"Room 9","kind":"SINGLE"}]}""";

	private static final Waiting W1 = new Waiting("W1", new EventValues("Lunch", FRIDAY.atTime(12, 0), FRIDAY.atTime(13, 0),
			ZONE.getId(), "", "From your message.", true, List.of()));

	private final Deque<String> replies = new ArrayDeque<>();

	private final List<String> requests = new ArrayList<>();

	private final ModelClient model = (messages, name, schema) -> {
		requests.add(messages.getLast().content());
		return new Reply(replies.remove(), "test/model", 1, 1, null);
	};

	private Optional<List<Described>> read(Typed typed, List<Waiting> waiting, String... answers) {
		replies.addAll(List.of(answers));
		return new OwnEventReader(model).read(typed, waiting, NOW, ZONE, ModelCallListener.NONE, RunBudgets.defaults());
	}

	private Described one(String request, String answer) {
		return read(new Typed(List.of(), request), List.of(), answer).orElseThrow().getFirst();
	}

	@Test
	void keepsWhatTheUserWrote() {
		assertThat(one(REQUEST, LUNCH)).isEqualTo(
				new Described(null, "Lunch with Nam", FRIDAY, LocalTime.of(12, 0), null, "Room 9", Kind.SINGLE, false));
		assertThat(requests.getFirst()).contains("2026-11-05 THURSDAY (today)\n", "2026-11-25 WEDNESDAY",
				"<waiting_events>\nnone\n", "<earlier_messages>\nnone\n", "<newest_message>\n" + REQUEST + "\n");
	}

	@Test
	void leavesOutWhatTheUserDidNotWrite() {
		assertThat(one(REQUEST, LUNCH.replace("lunch with Nam", "Business lunch with Nam")).title()).isEqualTo("Lunch with Nam");
		assertThat(one(REQUEST, LUNCH.replace("lunch with Nam", "Meeting")).title()).isNull();
		assertThat(one(REQUEST, LUNCH.replace("Room 9", "Room 10")).location()).isNull();
		Described noDay = one(REQUEST, LUNCH.replace("on Friday", "on Monday"));
		assertThat(noDay.date()).isNull();
		assertThat(noDay.unsure()).isTrue();
		Described noStart = one(REQUEST, LUNCH.replace("at 12:00", "at noon"));
		assertThat(noStart.start()).isNull();
		assertThat(noStart.unsure()).isTrue();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "tomorrow | none | 2026-11-06", "tonight | none | 2026-11-05", "to Sunday | SUNDAY | 2026-11-08", "on Friday | FRIDAY | 2026-11-06",
			"on Thursday | THURSDAY | 2026-11-12", "Sat | SATURDAY | 2026-11-07", "chiều mai | none | 2026-11-06",
			"thứ Hai | MONDAY | 2026-11-09", "thứ 6 này | FRIDAY | 2026-11-06", "chủ nhật | SUNDAY | 2026-11-08",
			"next Friday | FRIDAY | 2026-11-13", "20 November | none | 2026-11-13", "13/11 | MONDAY | -" })
	void countsSimpleDaysItself(String words, String weekday, String expected) {
		// The model always says 13 November, which is a Friday
		Described found = one("Add lunch " + words + " at 12:00", LUNCH.replace("2026-11-06", "2026-11-13")
			.replace("on Friday", words).replace("\"FRIDAY\"", "\"" + weekday + "\""));

		assertThat(found.date()).isEqualTo(expected.equals("-") ? null : LocalDate.parse(expected));
	}

	@Test
	void takesADayAndATimeFromTwoMessages() {
		Described found = read(new Typed(List.of("Add lunch with Nam to my calendar", "on Friday"), "at 12:00 for two hours"), List.of(),
				LUNCH.replace("\"end\":\"none\"", "\"end\":\"14:00\"").replace("at 12:00", "at 12:00 for two hours"))
			.orElseThrow()
			.getFirst();

		assertThat(found).isEqualTo(
				new Described(null, "Lunch with Nam", FRIDAY, LocalTime.of(12, 0), LocalTime.of(14, 0), null, Kind.SINGLE, false));
		assertThat(requests.getFirst()).contains("- Add lunch with Nam to my calendar\n- on Friday\n");
	}

	@Test
	void aCorrectionHoldsOnlyWhatChanges() {
		String later = """
				{"events":[{"changes":"W1","title":"lunch","date":"2026-11-06","date_words":"none","weekday":"none","start":"13:00",
				"end":"13:00","time_words":"13:00","location":"none","kind":"SINGLE"}]}""";

		Described found = read(new Typed(List.of(), "make lunch 13:00 instead"), List.of(W1), later).orElseThrow().getFirst();

		// The model repeated the old day, and the old end that no longer fits
		assertThat(found).isEqualTo(new Described("W1", "Lunch", null, LocalTime.of(13, 0), null, null, Kind.SINGLE, false));
		assertThat(requests.getFirst()).contains("\"label\" : \"W1\"", "FRIDAY 2026-11-06 12:00").doesNotContain("From your message");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "\"changes\":\"none\" | \"changes\":\"W7\" | label of a waiting event",
			"2026-11-06 | 2026-02-30 | a real day", "\"start\":\"12:00\" | \"start\":\"noon\" | a time as HH:MM" })
	void aWrongAnswerGoesBackOnceAndThenFails(String part, String wrong, String error) {
		String invalid = LUNCH.replace(part, wrong);
		Typed typed = new Typed(List.of(), REQUEST);

		assertThat(read(typed, List.of(), invalid, LUNCH)).isPresent();
		assertThat(requests.getLast()).contains(error);
		assertThat(read(typed, List.of(), invalid, invalid)).isEmpty();
	}

	@Test
	void everyExampleOfThePromptFitsTheSchema() {
		PromptTemplate template = PromptTemplate.load("own-event-reading", "v1");
		one(REQUEST, LUNCH);
		List<String> examples = Pattern.compile("(?m)^\\{\"events\".*$").matcher(requests.getFirst()).results().map(match -> match.group()).toList();

		assertThat(examples).hasSize(5);
		assertThat(examples).allSatisfy(example -> assertThat(new OutputValidator<>(template.schema(), Answer.class)
			.validate(example, answer -> List.of()).errors()).isEmpty());
	}

}
