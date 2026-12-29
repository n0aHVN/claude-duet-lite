package com.claudeduet.orchestrator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.claudeduet.agent.Finding;
import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.agent.WorkerResult.Counts;
import com.claudeduet.agent.WorkerResult.Gap;
import com.claudeduet.agent.WorkerResult.Gap.Kind;
import com.claudeduet.agent.WorkerResult.Reason;
import com.claudeduet.agent.WorkerResult.Status;
import com.claudeduet.grounding.ReadItems;
import com.claudeduet.orchestrator.FindingPairs.About;
import com.claudeduet.orchestrator.FindingPairs.Pair;
import com.claudeduet.orchestrator.FindingPairs.Relation;
import com.claudeduet.orchestrator.ReviewScope.Answer;
import com.claudeduet.orchestrator.ReviewText.Content;
import com.claudeduet.orchestrator.ReviewText.Disagreement;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewTextTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZONE);

	private static final Pair TIME_DIFFERS = new Pair("E1", "C1", About.TIME, Relation.DISAGREE);

	private static final String MOVED = "Lan moves the Alpha meeting to 15:00";

	private static ReviewScope scope(String language, String topic) {
		return ReviewScope.of(new Answer(language, topic, "none", "none", "none", "none"), NOW);
	}

	private static Map<String, Object> email(String id, String sender, String date) {
		return Map.of("source_id", "gmail:" + id, "retrieved_at", "2026-12-29T03:00:00Z", "excerpt", "", "missing_fields", List.of(),
				"metadata", (date != null) ? Map.of("sender", sender, "subject", "Alpha", "date", date)
						: Map.of("sender", sender, "subject", "Alpha"));
	}

	private static Map<String, Object> event(String id, Map<String, Object> more) {
		Map<String, Object> metadata = new LinkedHashMap<>(Map.of("title", "Alpha", "start", "2027-01-04T14:00:00+07:00",
				"end", "2027-01-04T15:00:00+07:00", "all_day", false));
		metadata.putAll(more);
		return Map.of("source_id", "calendar:" + id, "retrieved_at", "2026-12-29T03:00:00Z", "excerpt", "", "missing_fields",
				List.of(), "metadata", metadata);
	}

	@SafeVarargs
	private static ReadItems items(Map<String, Object>... records) {
		ReadItems items = new ReadItems(Map.of(), ZONE);
		items.add(JsonMapper.shared().valueToTree(Map.of("records", List.of(records))), false);
		return items;
	}

	private static Checked finding(String label, String statement, boolean uncertain, String... sources) {
		return new Checked(label, new Finding(List.of(), statement, List.of(sources), uncertain), Map.of());
	}

	private static WorkerResult result(Status status, Reason reason, ReadItems items, List<Gap> gaps, Checked... findings) {
		return new WorkerResult(status, reason, List.of(findings), gaps,
				new Counts(0, 0, findings.length, Map.of(), 0, 0, BigDecimal.ZERO), items);
	}

	private static WorkerResult lan() {
		return result(Status.COMPLETED, null, items(email("m1", "Lan <lan@example.com>", "2026-12-28T09:10:00+07:00")), List.of(),
				finding("E1", MOVED + " [S1]", false, "S1"));
	}

	private static WorkerResult alpha() {
		return result(Status.COMPLETED, null, items(event("e1", Map.of("updated", "2026-12-26T10:02:00Z", "location", "Room 5"))),
				List.of(), finding("C1", "The Alpha meeting is at 14:00", false, "S1"));
	}

	private static ReviewText text(String language, WorkerResult emails, WorkerResult events, List<Pair> pairs) {
		return new ReviewText(new Content(scope(language, "Alpha"), NOW, emails, events, pairs));
	}

	@Test
	void showsBothSidesOfADisagreementAndChoosesNone() {
		ReviewText text = text("en", lan(), alpha(), List.of(TIME_DIFFERS));

		assertThat(text.toString()).isEqualTo("""
				Days: emails 22/12–29/12, events 29/12–05/01 · Topic: Alpha

				Emails
				- Lan moves the Alpha meeting to 15:00 [1]

				Calendar
				- 04/01 14:00–15:00 "Alpha" [2]

				Emails and calendar disagree
				- Time of "Alpha". Email from Lan, 28/12 09:10: Lan moves the Alpha meeting to 15:00 [1]
				  Calendar, last changed 26/12 17:02: 04/01 14:00–15:00 [2]
				  I did not choose; please check which one is right.""");
		assertThat(text.disagreements()).containsExactly(new Disagreement(About.TIME, 1, 2));
		assertThat(text.sources()).extracting(source -> source.items().ids().get(source.label()))
			.containsExactly("gmail:m1", "calendar:e1");
	}

	@Test
	void speaksVietnamese() {
		assertThat(text("vi", lan(), alpha(), List.of(TIME_DIFFERS)).toString())
			.startsWith("Ngày: email 22/12–29/12, sự kiện 29/12–05/01 · Chủ đề: Alpha\n\nEmail\n")
			.contains("Email và lịch không khớp\n- Giờ của \"Alpha\". Email từ Lan, 28/12 09:10: ",
					"  Lịch, thay đổi lần cuối 26/12 17:02: 04/01 14:00–15:00 [2]", "Tôi không tự chọn");
	}

	@Test
	void severalEmailsAboutOneMeetingStandTogether() {
		WorkerResult emails = result(Status.COMPLETED, null,
				items(email("m1", "Lan <lan@example.com>", "2026-12-28T09:10:00+07:00"), email("m2", "ben@example.com", null)), List.of(),
				finding("E1", MOVED, false, "S1"), finding("E2", "Ben says 16:00", false, "S2"));

		ReviewText text = text("en", emails, result(Status.COMPLETED, null, items(event("e1", Map.of())), List.of(),
				finding("C1", "At 14:00", false, "S1")), List.of(TIME_DIFFERS, new Pair("E2", "C1", About.TIME, Relation.DISAGREE)));

		assertThat(text.toString()).contains("""
				- Time of "Alpha". Email from Lan, 28/12 09:10: Lan moves the Alpha meeting to 15:00 [1]
				  Email from ben@example.com, date not known: Ben says 16:00 [2]
				  Calendar, last changed (date not known): 04/01 14:00–15:00 [3]
				  I did not choose""");
		assertThat(text.disagreements()).hasSize(2);
	}

	@Test
	void placeAndAgreement() {
		assertThat(text("en", lan(), alpha(), List.of(new Pair("E1", "C1", About.PLACE, Relation.DISAGREE),
				new Pair("E1", "C1", About.STATE, Relation.AGREE))).toString())
			.contains("Calendar, last changed 26/12 17:02: Room 5 [2]", "Emails and calendar agree\n- State of \"Alpha\" [1] [2]");
		assertThat(text("en", lan(), alpha(), List.of(new Pair("E1", "C1", About.TIME, Relation.AGREE))).toString())
			.contains("- No disagreement was found in what was read", "- Time of \"Alpha\" [1] [2]");
	}

	@Test
	void saysWhenNothingWasCompared() {
		assertThat(text("en", lan(), alpha(), null).toString()).contains("- Not compared, because this step failed");
		assertThat(text("en", lan(), result(Status.COMPLETED, null, items(), List.of()), null).toString())
			.contains("Calendar\n- Nothing found", "- Nothing to compare");
	}

	@Test
	void aPartialReportNeverSaysThatAllIsWell() {
		WorkerResult late = result(Status.LIMIT_REACHED, Reason.OUT_OF_TIME, lan().items(), List.of(), lan().findings().getFirst());
		String unfinished = text("en", late, alpha(), List.of(new Pair("E1", "C1", About.TIME, Relation.AGREE))).toString();
		String half = text("en", lan(), result(Status.FAILED, Reason.OUT_OF_TIME, items(), List.of()), null).toString();

		assertThat(unfinished).contains("Nothing can be said for sure", "The email helper did not finish: it took too long")
			.doesNotContain("calendar agree", "No disagreement");
		assertThat(half).contains("- Unknown: the calendar helper failed, it took too long", "- Not compared, because one helper failed")
			.doesNotContain("calendar agree", "No disagreement", "Nothing found");
	}

	@Test
	void namesWhatIsMissingAndUncertain() {
		List<Gap> gaps = List.of(new Gap(Kind.MORE_THAT_DAY, LocalDate.of(2026, 12, 28)),
				new Gap(Kind.DAY_NOT_READ, LocalDate.of(2026, 12, 24)), new Gap(Kind.DAY_NOT_READ, LocalDate.of(2026, 12, 22)),
				new Gap(Kind.DAY_NOT_READ, LocalDate.of(2026, 12, 23)), new Gap(Kind.MORE_TO_OPEN, null), new Gap(Kind.MORE_FINDINGS, null));
		WorkerResult emails = result(Status.COMPLETED, null, lan().items(), gaps, finding("E1", MOVED, true, "S1"));

		assertThat(text("en", emails, alpha(), List.of()).toString()).contains("to 15:00 (uncertain) [1]").endsWith("""
				Missing or uncertain
				- 28/12 had more emails than were read
				- Emails of 22/12–24/12 were not read
				- Some emails were seen only as a short preview
				- The email helper had more findings than fit here
				- Findings marked as uncertain: 1""");
	}

	@Test
	void wholeDaysAndEventsWithoutDetails() {
		WorkerResult events = result(Status.COMPLETED, null,
				items(event("e1", Map.of("start", "2027-01-04", "end", "2027-01-06", "all_day", true)),
						event("e2", Map.of("title", "", "start", "2027-01-04T22:00:00+07:00", "end", "2027-01-05T01:00:00+07:00"))),
				List.of(), finding("C1", "Trip", false, "S1"), finding("C2", "Night", false, "S2"), finding("C3", "Trip again", false, "S1"));

		String text = new ReviewText(new Content(scope("en", "none"), NOW, result(Status.COMPLETED, null, items(), List.of()), events, null))
			.toString();

		assertThat(text).contains("All topics", """
				Calendar
				- 04/01–05/01 all day "Alpha" [1]
				- 04/01 22:00–05/01 01:00 (no title) [2]

				""");
	}

	@Test
	void namesBothReasonsWhenNobodyFinished() {
		assertThat(ReviewText.failure(scope("en", "Alpha"), Reason.RETRIEVAL_FAILED, Reason.TOKEN_LIMIT)).contains(
				"- The email helper did not finish: it could not read its source",
				"- The calendar helper did not finish: there was too much to read");
	}

}
