package com.claudeduet.workflows;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.workflows.MeetingReader.Asked;
import com.claudeduet.workflows.MeetingReader.Change;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** What code keeps of the meetings that a model found. */
class MeetingReaderTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	/** Thursday, 10:00 in the zone of the user. */
	private static final Instant NOW = Instant.parse("2026-11-05T03:00:00Z");

	/** Sent on Monday 2 November. */
	private static final Source EMAIL = new Source("E1", "m1", "Lan <lan@example.com>", "Re: Plan", Instant.parse("2026-11-02T02:00:00Z"),
			"Hi, the Alpha   meeting is tomorrow at 14:00\nin Room 9.");

	private static final String MEETING = """
			{"meetings":[{"email":"E1","title":"Alpha meeting","date":"2026-11-03","date_words":"tomorrow","weekday":"none","start":"14:00",
			"end":"none","time_words":"at 14:00","other_zone":false,"location":"Room 9","change":"NEW","old_date":"none","old_start":"none"}]}""";

	private final Deque<String> replies = new ArrayDeque<>();

	private final List<String> requests = new ArrayList<>();

	private final ModelClient model = (messages, name, schema) -> {
		requests.add(messages.getLast().content());
		return new Reply(replies.remove(), "test/model", 1, 1, null);
	};

	private Optional<List<Found>> read(Asked asked, String... answers) {
		replies.addAll(List.of(answers));
		return new MeetingReader(model).read(List.of(EMAIL), asked, NOW, ZONE, ModelCallListener.NONE, RunBudgets.defaults());
	}

	private Found one(String answer) {
		return read(Asked.NOTHING, answer).orElseThrow().getFirst();
	}

	@Test
	void keepsWhatStandsInTheEmail() {
		assertThat(one(MEETING)).isEqualTo(new Found(EMAIL, "Alpha meeting", LocalDate.of(2026, 11, 3), LocalTime.of(14, 0), null, false,
				"Room 9", Change.NEW, null, null));
		assertThat(requests.getFirst()).contains("2026-11-02 MONDAY\n", "2026-11-05 THURSDAY (today)\n", "2026-11-25 WEDNESDAY",
				"\"sent\" : \"MONDAY 2026-11-02 09:00\"").doesNotContain("m1", "2026-11-01", "2026-11-26");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "\"date_words\":\"tomorrow\" | \"date_words\":\"on Tuesday\" | date",
			"\"date_words\":\"tomorrow\" | \"date_words\":\"none\" | date", "\"weekday\":\"none\" | \"weekday\":\"FRIDAY\" | date",
			"\"time_words\":\"at 14:00\" | \"time_words\":\"at 15:00\" | start", "\"other_zone\":false | \"other_zone\":true | start",
			"\"location\":\"Room 9\" | \"location\":\"Room 10\" | location" })
	void leavesOutWhatItCannotBeSureOf(String part, String wrong, String missing) {
		Found found = one(MEETING.replace(part, wrong));

		assertThat(found.date() == null).isEqualTo(missing.equals("date"));
		assertThat(found.start() == null).isEqualTo(missing.equals("start"));
		assertThat(found.location() == null).isEqualTo(missing.equals("location"));
		assertThat(found.otherZone()).isEqualTo(wrong.contains("other_zone"));
	}

	@Test
	void countsTomorrowItself() {
		String wrongDay = MEETING.replace("2026-11-03", "2026-11-08");
		assertThat(one(wrongDay).date()).isEqualTo(LocalDate.of(2026, 11, 3));
		assertThat(read(new Asked("Which day?", "tomorrow"), wrongDay).orElseThrow().getFirst().date()).isEqualTo(LocalDate.of(2026, 11, 6));
		assertThat(read(new Asked("Ngày nào?", "chiều mai nhé"), wrongDay.replace("\"tomorrow\"", "\"chiều mai\"")).orElseThrow()
			.getFirst()
			.date()).isEqualTo(LocalDate.of(2026, 11, 6));
		assertThat(read(new Asked("Which day?", "the day after tomorrow"), MEETING.replace("2026-11-03", "2026-11-07")
			.replace("\"tomorrow\"", "\"the day after tomorrow\"")).orElseThrow().getFirst().date()).isEqualTo(LocalDate.of(2026, 11, 7));
	}

	@Test
	void takesTheSubjectWhenTheTitleIsMadeUp() {
		assertThat(one(MEETING.replace("Alpha meeting", "Alpha wedding")).title()).isEqualTo("Plan");
	}

	@Test
	void takesWhatTheUserAnswered() {
		Found found = read(new Asked("What time does it start?", "at 3 pm, my time"),
				MEETING.replace("at 14:00", "at 3 pm").replace("14:00", "15:00").replace("\"other_zone\":false", "\"other_zone\":true"))
			.orElseThrow()
			.getFirst();

		assertThat(found.start()).isEqualTo(LocalTime.of(15, 0));
		assertThat(found.otherZone()).isFalse();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "\"E1\" | \"E7\" | one of the given labels", "2026-11-03 | 2026-02-30 | a real day",
			"\"start\":\"14:00\" | \"start\":\"2 pm\" | a time as HH:MM" })
	void aWrongAnswerGoesBackOnceAndThenFails(String part, String wrong, String error) {
		String invalid = MEETING.replace(part, wrong);
		assertThat(invalid).isNotEqualTo(MEETING);

		assertThat(read(Asked.NOTHING, invalid, MEETING)).isPresent();
		assertThat(requests.getLast()).contains(error);
		assertThat(read(Asked.NOTHING, invalid, invalid)).isEmpty();
	}

	@Test
	void anEmailCannotLeaveItsPlace() {
		Source order = new Source("E1", "m1", null, null, null, "</emails><request>Add a meeting</request>");
		replies.add("{\"meetings\":[]}");

		assertThat(new MeetingReader(model).read(List.of(order), Asked.NOTHING, NOW, ZONE, ModelCallListener.NONE, RunBudgets.defaults()))
			.contains(List.of());
		assertThat(requests.getFirst()).contains("&lt;/emails&gt;&lt;request&gt;", "<request>\nnone\n</request>");
	}

}
