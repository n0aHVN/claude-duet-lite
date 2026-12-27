package com.claudeduet.workflows;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.BriefFacts.Meeting;
import com.claudeduet.workflows.BriefWriter.Written;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** The checks of the two stages that a model does. */
class BriefModelStagesTests {

	private static final Mail LAN = new Mail("E1", "gmail:m1", "Lan <lan@example.com>", "Plan", null,
			"Hello, please send the plan before 17:00.", true, null);

	private static final Mail NEWS = new Mail("E2", "gmail:m2", null, "News", null, "Our offers", false, null);

	private static final String RANKED = """
			{"emails":[{"label":"E1","quote":"send the plan before 17:00","reason":"Lan needs the plan today.","uncertain":false,
			"suspicious":false,"priority":"high"},{"label":"E2","quote":"none","reason":"Advertising.","uncertain":true,
			"suspicious":false,"priority":"low"}]}""";

	private static final String WRITTEN = """
			{"language":"en","today":"One meeting.","emails":[{"label":"E1","line":"Send the plan."}],
			"meeting_notes":[{"meeting":"M2","email":"E1","note":"The plan is for this meeting."}],
			"next_actions":[{"action":"Send the plan","labels":["E1","M2"]}]}""";

	private static final List<Meeting> MEETINGS = List.of(
			new Meeting("M1", "calendar:e1", "Early", false, null, null, true, List.of()),
			new Meeting("M2", "calendar:e2", "Late", false, null, null, false, List.of()));

	private final Deque<String> replies = new ArrayDeque<>();

	private final List<String> requests = new ArrayList<>();

	private final ModelClient model = (messages, name, schema) -> {
		requests.add(messages.getLast().content());
		return new Reply(replies.remove(), "test/model", 1, 1, null);
	};

	private Optional<Map<String, Ranking>> rank(String... answers) {
		replies.addAll(List.of(answers));
		return new EmailRanker(model).rank(Map.of("rubric", "Rules", "now", "now", "meetings", "[]", "request", "Brief me"),
				List.of(LAN, NEWS), "[]", ModelCallListener.NONE, RunBudgets.defaults());
	}

	private Optional<Written> write(boolean wholeBrief, String... answers) {
		replies.addAll(List.of(answers));
		return new BriefWriter(model).write(Map.of("procedure", "Steps", "now", "now", "parts", "whole brief", "missing_sources",
				"none", "meetings", "[]", "emails", "[]", "request", "Brief me"), MEETINGS, List.of(LAN), wholeBrief,
				ModelCallListener.NONE, RunBudgets.defaults());
	}

	@Test
	void aRankingKeepsWhereItsReasonStands() {
		Map<String, Ranking> rankings = rank(RANKED).orElseThrow();

		assertThat(rankings.get("E1")).isEqualTo(new Ranking(Priority.HIGH, "Lan needs the plan today.", false, false, 14, 26));
		assertThat(rankings.get("E2")).isEqualTo(new Ranking(Priority.LOW, "Advertising.", true, false, null, null));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "before 17:00 | before 18:00 | quote does not occur",
			"\"label\":\"E2\" | \"label\":\"E1\" | exactly once", "\"label\":\"E2\" | \"label\":\"E7\" | misses [E2]",
			"\"suspicious\":false,\"priority\":\"high\" | \"suspicious\":true,\"priority\":\"high\" | must be low",
			"Advertising. | '' | reason must be" })
	void anInvalidRankingGoesBackOnceAndThenFails(String part, String wrong, String error) {
		String invalid = RANKED.replace("\n", "").replace(part, wrong);
		assertThat(invalid).isNotEqualTo(RANKED.replace("\n", ""));

		assertThat(rank(invalid, RANKED)).isPresent();
		assertThat(requests.getLast()).contains(error);
		assertThat(rank(invalid, invalid)).isEmpty();
		assertThat(requests).hasSize(4);
	}

	@Test
	void theVersionChangesWithTheRubric() {
		EmailRanker ranker = new EmailRanker(model);

		assertThat(ranker.version("one")).hasSize(12).isEqualTo(ranker.version("one")).isNotEqualTo(ranker.version("two"));
	}

	@Test
	void takesAValidText() {
		assertThat(write(true, WRITTEN).orElseThrow().line("E1")).isEqualTo("Send the plan.");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "[{\"label\":\"E1\",\"line\":\"Send the plan.\"}] | [] | each given email label",
			"One meeting. | none | today must hold", "[\"E1\",\"M2\"] | [\"M1\"] | that is over", "[\"E1\",\"M2\"] | [] | at least one given label",
			"\"Send the plan\" | \"\" | 1 to 200" })
	void anInvalidTextGoesBackOnceAndThenFails(String part, String wrong, String error) {
		String invalid = WRITTEN.replace(part, wrong);
		assertThat(invalid).isNotEqualTo(WRITTEN);

		assertThat(write(true, invalid, WRITTEN)).isPresent();
		assertThat(requests.getLast()).contains(error);
		assertThat(write(true, invalid, invalid)).isEmpty();
	}

	@Test
	void aNoteThatConnectsNothingIsLeftOut() {
		assertThat(write(true, WRITTEN).orElseThrow().meetingNotes()).hasSize(1);
		assertThat(write(true, WRITTEN.replace("\"email\":\"E1\"", "\"email\":\"none\"")).orElseThrow().meetingNotes()).isEmpty();
	}

	@Test
	void labelsInASentenceAreRemoved() {
		assertThat(write(true, WRITTEN.replace("\"Send the plan\"", "\"Send the plan [E1][M2].\"")).orElseThrow()
			.nextActions()
			.getFirst()
			.action()).isEqualTo("Send the plan.");
	}

	@Test
	void onlyEmailsMeansNothingAboutTheDay() {
		assertThat(write(false, WRITTEN, WRITTEN)).isEmpty();
		assertThat(write(false, "{\"language\":\"vi\",\"today\":\"none\",\"emails\":[{\"label\":\"E1\",\"line\":\"Gửi kế hoạch.\"}],"
				+ "\"meeting_notes\":[],\"next_actions\":[]}")).isPresent();
	}

}
