package com.claudeduet.workflows;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.BriefFacts.Meeting;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class BriefFactsTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	/** 11:00 for the user. */
	private static final Instant NOW = Instant.parse("2026-12-28T04:00:00Z");

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

	private final List<Map<String, Object>> records = new ArrayList<>();

	private void event(String id, String start, String end) {
		Map<String, Object> details = new LinkedHashMap<>(Map.of("title", "Title " + id, "all_day", start.length() == 10));
		details.put("start", start);
		if (end != null) {
			details.put("end", end);
		}
		records.add(Map.of("source_id", "calendar:" + id, "metadata", details));
	}

	private List<Meeting> meetings() {
		return BriefFacts.meetings(JsonMapper.shared().valueToTree(Map.of("records", records)), NOW, ZONE);
	}

	@Test
	void sortsMarksClashesAndWhatIsOverInTheZoneOfTheUser() {
		event("late", "2026-12-28T15:00:00+07:00", "2026-12-28T16:00:00+07:00");
		event("open", "2026-12-28T10:30:00+07:00", null);
		event("other-zone", "2026-12-28T03:00:00Z", "2026-12-28T04:00:00Z");
		event("next", "2026-12-28T11:00:00+07:00", "2026-12-28T12:00:00+07:00");
		event("holiday", "2026-12-28", "2026-12-29");

		assertThat(meetings()).extracting(Meeting::label, Meeting::id, one -> one.startText(TODAY), one -> one.endText(TODAY),
				Meeting::over, Meeting::clashes)
			.containsExactly(tuple("M1", "calendar:holiday", null, null, false, List.of()),
					tuple("M2", "calendar:other-zone", "10:00", "11:00", true, List.of("M3")),
					tuple("M3", "calendar:open", "10:30", null, false, List.of("M2")),
					tuple("M4", "calendar:next", "11:00", "12:00", false, List.of()),
					tuple("M5", "calendar:late", "15:00", "16:00", false, List.of()));
	}

	@Test
	void showsTheDateOfATimeOnAnotherDay() {
		event("night", "2026-12-27T23:00:00+07:00", "2026-12-28T01:00:00+07:00");

		assertThat(BriefFacts.forModel(meetings(), TODAY)).contains("\"start\" : \"2026-12-27 23:00\"", "\"end\" : \"01:00\"",
				"\"over\" : true");
	}

	@Test
	void readsEmailsFromNoonOfTheDayBeforeAndTheWholeDay() {
		assertThat(BriefFacts.emails(NOW, ZONE).from().toInstant()).isEqualTo("2026-12-27T05:00:00Z");
		assertThat(BriefFacts.emails(NOW, ZONE).to().toInstant()).isEqualTo(NOW);
		// 00:30 for the user, while it is still the day before in UTC
		assertThat(BriefFacts.today(Instant.parse("2026-12-27T17:30:00Z"), ZONE).from().toInstant())
			.isEqualTo("2026-12-27T17:00:00Z");
	}

	@Test
	void givesTheModelOnlyTheBeginningOfAnEmailAndNoId() {
		Mail mail = new Mail("E1", "gmail:m1", null, "Plan", "2026-12-28T01:30:00Z", "x".repeat(2000), true, null);

		assertThat(BriefFacts.forModel(List.of(mail), ZONE)).contains("\"x".concat("x".repeat(1499)).concat("\""),
				"\"text_is_cut\" : true", "\"sender\" : \"unknown\"", "2026-12-28 08:30").doesNotContain("m1", "priority");
	}

}
