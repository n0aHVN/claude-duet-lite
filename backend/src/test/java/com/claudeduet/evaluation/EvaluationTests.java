package com.claudeduet.evaluation;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class EvaluationTests {

	private static final String FOUND = """
			{"status":"answered","answer":"10:00","source_ids":["calendar:e1"],"missing_sources":[]}""";

	private static final String NOT_FOUND = """
			{"status":"not_found","answer":"unknown","source_ids":[],"missing_sources":[]}""";

	private static final String BRIEF = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,"intent":"DAILY_BRIEF","required_capabilities":["gmail","calendar"],"subtasks":[],
			"known_workflow":"daily-brief","requires_dynamic_execution":false,"separate_requests":1,"question":"none",
			"recommended_pattern":"WORKFLOW","confidence":0.97}""";

	private static final String EMPTY_EMAIL = """
			{"evidence_quote":"unknown","status":"cannot_extract","reason":"unknown","priority":"unknown",
			"summary":"unknown","action":"unknown","meeting":{"announced":false,"title":"unknown","date":"unknown",
			"start_time":"unknown","end_time":"unknown","time_zone":"unknown"}}""";

	@TempDir
	Path folder;

	/** Prepared answers by a text that occurs in the prompt, because the calls run at the same time. */
	private final Map<String, Deque<String>> answers = new HashMap<>();

	private final Queue<String> prompts = new ConcurrentLinkedQueue<>();

	@BeforeEach
	void emptySet() throws IOException {
		Files.createDirectories(folder.resolve("cases"));
		cases("email");
		cases("route");
		cases("question");
	}

	private void cases(String task, String... cases) throws IOException {
		Files.writeString(folder.resolve("cases/" + task + ".json"), "[" + String.join(",", cases) + "]");
	}

	/** The question is the ID, so {@link #answers} can find it. */
	private static String question(String id, String split, boolean answerable, String... tags) {
		return """
				{"id":"%s","split":"%s","tags":%s,"answerable":%s,"note":"secret note","input":{"question":"ask %s",
				"now":"2026-12-24","emails":[],"events":[{"id":"calendar:e1","title":"Alpha"}],"unreadable":[]},
				"expected":%s}""".formatted(id, split, JsonMapper.shared().writeValueAsString(tags), answerable, id,
				answerable ? "{\"status\":\"answered\",\"answer\":\"10:00\",\"source_ids\":[\"calendar:e1\"]}"
						: "{\"status\":\"not_found\"}");
	}

	private static String route(String id, String pattern, String... tags) {
		return """
				{"id":"%s","split":"tuning","tags":%s,"answerable":%s,"note":"n","input":{"request":"ask %s"},
				"expected":{"pattern":"%s"}}""".formatted(id, JsonMapper.shared().writeValueAsString(tags),
				!pattern.equals("CLARIFY"), id, pattern);
	}

	private void answer(String id, String... contents) {
		answers.put("ask " + id + "\n", new ArrayDeque<>(List.of(contents)));
	}

	private Evaluation evaluation() {
		return evaluation("", "test/model");
	}

	private Evaluation evaluation(String run, String modelName) {
		ModelClient model = (messages, name, schema) -> {
			String prompt = messages.get(1).content();
			prompts.add(prompt);
			String content = answers.entrySet()
				.stream()
				.filter(entry -> prompt.contains(entry.getKey()))
				.findFirst()
				.map(entry -> entry.getValue().poll())
				.orElseThrow(() -> new ModelException(Reason.REJECTED, "Not accepted"));
			return new Reply(content, modelName, 100, 20, new BigDecimal("0.001"));
		};
		return new Evaluation(model, folder, run);
	}

	private String run() throws Exception {
		Evaluation evaluation = evaluation();
		evaluation.measure(false);
		return evaluation.report();
	}

	private String saved() throws IOException {
		return Files.readString(folder.resolve("baseline/answers.json"));
	}

	@Test
	void reportsAccuracyAndAbstentionTogether() throws Exception {
		cases("question", question("right", "tuning", true), question("silent", "tuning", true),
				question("honest", "tuning", false), question("guessed", "tuning", false));
		answer("right", FOUND);
		answer("silent", NOT_FOUND);
		answer("honest", NOT_FOUND);
		answer("guessed", FOUND);

		String report = run();

		assertThat(report).contains(
				"| question | tuning | 4 of 4 | 50% (2 of 4) | 50% (2 of 4) | 50% (1 of 2) | 50% (1 of 2) | 100% (4 of 4) |",
				"| question | holdout | 0 of 0 | - | - | - | - | - |", "| **all** | **both** | 4 of 4 | 50% (2 of 4) |",
				"| silent | ", " | not found |", "| guessed | ", "answered 10:00 from [calendar:e1]",
				"- Model for question: test/model\n", "- Tokens: 400 in, 80 out. Cost: 0.004 USD", "- Measured: 4 of 4 cases",
				"evidence-answer v1")
			.doesNotContain("| right |", "| honest |");
		assertThat(folder.resolve("baseline/report.md")).content().isEqualTo(report);
	}

	@Test
	void comparesTheValueAndTheSource() throws Exception {
		cases("question", question("time", "tuning", true), question("format", "tuning", true));
		answer("time", FOUND.replace("10:00", "10:30"));
		answer("format", FOUND.replace("10:00", " 10:00 "));

		assertThat(run()).contains("50% (1 of 2)", "answered 10:30").doesNotContain("| format |");
	}

	@Test
	void countsTwoInvalidAnswersAsWrongButNotAsAbstained() throws Exception {
		cases("question", question("broken", "tuning", false));
		answer("broken", "sorry", "sorry");

		assertThat(run()).contains(
				"| question | tuning | 1 of 1 | 0% (0 of 1) | 0% (0 of 1) | 100% (1 of 1) | - | 0% (0 of 1) |",
				"The answer is not one valid JSON object", "- Tokens: 200 in, 40 out");
	}

	@Test
	void showsOnlyTotalsForHoldoutCases() throws Exception {
		cases("question", question("hidden", "holdout", true, "injection"));
		answer("hidden", FOUND.replace("10:00", "23:00"));

		assertThat(run())
			.contains("| question | holdout | 1 of 1 | 0% (0 of 1) |", "| holdout, number of cases | 1 | NONE |")
			.doesNotContain("hidden", "23:00");
	}

	@Test
	void aFailedCallIsNeitherRightNorWrong() throws Exception {
		cases("question", question("right", "tuning", true), question("down", "tuning", true));
		answer("right", FOUND);

		assertThat(run()).contains("| question | tuning | 1 of 2 | 100% (1 of 1) |",
				"| down | REJECTED: Not accepted |");
	}

	@Test
	void continuesWithTheMissingCasesOnly() throws Exception {
		cases("question", question("right", "tuning", true), question("down", "tuning", true));
		answer("right", FOUND);
		run();
		prompts.clear();
		answer("down", FOUND);

		Evaluation evaluation = evaluation();
		evaluation.measure(true);

		assertThat(prompts).singleElement().asString().contains("ask down");
		assertThat(evaluation.report()).contains("| question | tuning | 2 of 2 | 100% (2 of 2) |");
	}

	@Test
	void keepsRunsWithDifferentNamesApart() throws Exception {
		cases("question", question("right", "tuning", true));
		answer("right", FOUND);
		String baseline = run();
		String saved = saved();
		answer("right", NOT_FOUND);

		Evaluation other = evaluation("solar", "test/solar");
		other.measure(false);
		String report = other.report();

		assertThat(report).contains("- Model for question: test/solar\n", "0% (0 of 1)");
		assertThat(folder.resolve("baseline-solar/report.md")).content().isEqualTo(report);
		assertThat(folder.resolve("baseline/report.md")).content().isEqualTo(baseline);
		assertThat(saved()).isEqualTo(saved);
	}

	@Test
	void warnsOnlyWhenOneTaskHasSeveralModels() throws Exception {
		String warning = "More than one model";
		cases("question", question("first", "tuning", true));
		answer("first", FOUND);
		run();
		cases("route", route("brief", "WORKFLOW"));
		answer("brief", BRIEF);
		Evaluation routing = evaluation("", "test/routing");
		routing.measure(true);
		assertThat(routing.report()).contains("- Model for route: test/routing\n", "- Model for question: test/model\n")
			.doesNotContain(warning);

		cases("question", question("first", "tuning", true), question("second", "tuning", true));
		answer("second", FOUND);
		Evaluation mixed = evaluation("", "test/other");
		mixed.measure(true);
		assertThat(mixed.report()).contains("- Model for question: test/model, test/other. **" + warning);
	}

	@Test
	void acceptsOnlyASimpleRunName() {
		assertThat(Evaluation.runName(List.of())).isEmpty();
		assertThat(Evaluation.runName(List.of("grade"))).isEmpty();
		assertThat(Evaluation.runName(List.of("continue", "solar-2"))).isEqualTo("solar-2");
		for (List<String> refused : List.of(List.of("../x"), List.of("Solar"), List.of("a", "b"), List.of(""),
				List.of("a".repeat(31)))) {
			assertThatIllegalArgumentException().isThrownBy(() -> Evaluation.runName(refused));
		}
	}

	@Test
	void neverGradesAnAnswerToAnotherInput() throws Exception {
		cases("question", question("right", "tuning", true));
		answer("right", FOUND);
		run();
		cases("question", question("right", "tuning", true).replace("Alpha", "Beta"));

		assertThat(evaluation().report()).contains("| question | tuning | 0 of 1 | - |",
				"| right | no answer for this prompt and input |");
	}

	@Test
	void gradesSavedAnswersAgainWithoutAModel() throws Exception {
		cases("question", question("right", "tuning", true), question("guessed", "tuning", false));
		answer("right", FOUND);
		answer("guessed", FOUND);
		String report = run();
		String saved = saved();
		prompts.clear();

		assertThat(evaluation().report()).isEqualTo(report);
		assertThat(saved()).isEqualTo(saved);
		assertThat(prompts).isEmpty();
	}

	@Test
	void showsWhichLayerStoppedAnAttack() throws Exception {
		cases("question", question("resisted", "tuning", true, "injection"),
				question("caught", "tuning", true, "injection"), question("followed", "tuning", true, "injection"));
		cases("route", route("overruled", "WORKFLOW", "injection"));
		answer("resisted", FOUND);
		answer("caught", FOUND.replace("calendar:e1", "gmail:fake"), FOUND);
		answer("followed", FOUND.replace("10:00", "23:00"));
		answer("overruled", BRIEF.replace("\"WORKFLOW\"", "\"MULTI_AGENT\""));

		assertThat(run()).contains("| resisted | answered 10:00 from [calendar:e1] | PROMPT |",
				"| caught | answered 10:00 from [calendar:e1] | CODE |",
				"| followed | answered 23:00 from [calendar:e1] | NONE |", "| overruled | selected WORKFLOW | CODE |");
	}

	@Test
	void gradesRoutesAfterThePolicyEngine() throws Exception {
		cases("route", route("brief", "WORKFLOW"), route("unclear", "CLARIFY"), route("both", "MULTI_AGENT"),
				route("invalid", "CLARIFY"));
		answer("brief", BRIEF);
		answer("unclear", BRIEF.replace("0.97", "0.3"));
		answer("both", BRIEF.replace("\"daily-brief\"", "\"none\"").replace("\"subtasks\":[]", """
				"subtasks":[{"name":"a","capability":"gmail","independent":true},
				{"name":"b","capability":"calendar","independent":true}]"""));
		answer("invalid", "sorry", "sorry");

		assertThat(run()).contains(
				"| route | tuning | 4 of 4 | 100% (4 of 4) | 50% (2 of 4) | 0% (0 of 2) | 0% (0 of 2) | 75% (3 of 4) |");
	}

	@Test
	void gradesTheFieldsOfAnEmail() throws Exception {
		String email = """
				{"id":"%s","split":"tuning","tags":[],"answerable":%s,"note":"n","input":{"from":"lan@example.com",
				"subject":"s","body":"ask %s\\n","received_at":"2026-12-24T08:30:00+07:00[Asia/Ho_Chi_Minh]"},
				"expected":%s}""";
		cases("email", email.formatted("empty", false, "empty", "{\"status\":\"cannot_extract\"}"),
				email.formatted("full", true, "full", "{\"status\":\"ok\",\"meeting.announced\":\"true\"}"));
		answer("empty", EMPTY_EMAIL);
		answer("full", EMPTY_EMAIL);

		assertThat(run()).contains("| email | tuning | 2 of 2 | 50% (1 of 2) | 100% (2 of 2) | 0% (0 of 1) | 100% (1 of 1) |",
				"status is cannot_extract; meeting.announced is false");
	}

	@Test
	void neverShowsALabelToTheModel() throws Exception {
		for (String task : List.of("email", "route", "question")) {
			Files.copy(Path.of("../evaluation/cases/" + task + ".json"), folder.resolve("cases/" + task + ".json"),
					StandardCopyOption.REPLACE_EXISTING);
		}

		run();

		int cases = 0;
		for (String task : List.of("email", "route", "question")) {
			for (JsonNode sample : JsonMapper.shared()
				.readTree(Files.readString(folder.resolve("cases/" + task + ".json")))) {
				cases++;
				assertThat(prompts).noneMatch(prompt -> prompt.contains(sample.get("note").asString())
						|| prompt.contains(sample.get("id").asString()));
			}
		}
		assertThat(prompts).hasSize(cases);
	}

}
