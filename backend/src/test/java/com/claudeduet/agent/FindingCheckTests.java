package com.claudeduet.agent;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.Finding.Quote;
import com.claudeduet.agent.FindingCheck.Refusal;
import com.claudeduet.agent.FindingCheck.Result;
import com.claudeduet.grounding.Passages.Passage;
import com.claudeduet.grounding.ReadItems;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class FindingCheckTests {

	private final ReadItems items = new ReadItems(Map.of(), ZoneId.of("Asia/Ho_Chi_Minh"));

	/** S1 was opened, S2 was only listed. */
	@BeforeEach
	void read() {
		add("a", "Hi, the Alpha meeting moves to 15:00. Lan", true);
		add("b", "Budget for", false);
	}

	private void add(String id, String text, boolean opened) {
		items.add(JsonMapper.shared().valueToTree(Map.of("records", List.of(Map.of("source_id", "gmail:" + id, "retrieved_at",
				"2026-12-26T09:00:00Z", "excerpt", text, "metadata", Map.of("subject", "Alpha"), "missing_fields", List.of())))), opened);
	}

	private static Finding finding(List<String> sources, Quote... quotes) {
		return new Finding(List.of(quotes), "The Alpha meeting moves to 15:00", sources, false);
	}

	private Result check(Finding... findings) {
		return FindingCheck.check(List.of(findings), items, "E");
	}

	@Test
	void keepsWhatIsProvenAndRemembersThePlace() {
		Result result = check(finding(List.of("S1"), new Quote("S1", "wrong words"), new Quote("S1", "the alpha  meeting moves")));

		assertThat(result.accepted()).extracting(Checked::label).containsExactly("E1");
		assertThat(result.accepted().getFirst().places()).isEqualTo(Map.of("S1", new Passage(4, 23)));
		assertThat(result.refused()).isEmpty();
	}

	@Test
	void dropsAFindingWithASourceThatWasNotRead() {
		Result result = check(finding(List.of("S1", "S9"), new Quote("S1", "moves to 15:00")), finding(List.of("C1")),
				finding(List.of("gmail:a")));

		assertThat(result.accepted()).isEmpty();
		assertThat(result.refused()).isEqualTo(Map.of(Refusal.UNKNOWN_SOURCE, 3));
	}

	@Test
	void dropsAnOpenedEmailWithoutWordsThatAreInIt() {
		Result result = check(finding(List.of("S1"), new Quote("S1", "moves to 16:00")), finding(List.of("S1")),
				finding(List.of("S1", "S2"), new Quote("S2", "Budget for")));

		assertThat(result.accepted()).isEmpty();
		assertThat(result.refused()).isEqualTo(Map.of(Refusal.QUOTE_NOT_FOUND, 3));
	}

	@Test
	void anEmailThatWasOnlyListedNeedsNoQuote() {
		Result result = check(finding(List.of("S9")), finding(List.of("S2")), finding(List.of("S2"), new Quote("S2", "invented")));

		assertThat(result.accepted()).extracting(Checked::label).as("numbered without a gap").containsExactly("E1", "E2");
		assertThat(result.accepted()).allSatisfy(checked -> assertThat(checked.places()).isEmpty());
	}

	@Test
	void showsNoContentInALogLine() {
		assertThat(check(finding(List.of("S1"), new Quote("S1", "moves to 15:00"))).toString()).doesNotContain("15:00", "Alpha");
	}

}
