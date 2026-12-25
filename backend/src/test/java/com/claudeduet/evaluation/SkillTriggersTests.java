package com.claudeduet.evaluation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.claudeduet.evaluation.SkillTriggers.Score;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.skills.SkillLibrary;
import com.claudeduet.skills.SkillSelector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class SkillTriggersTests {

	private static final Path CASES = Path.of("../evaluation/skill-triggers/cases.json");

	@TempDir
	Path folder;

	/** Answers by the text of the request, because the calls run at the same time. */
	private Score run(Map<String, String> answers) throws Exception {
		List<Map<String, String>> cases = new ArrayList<>();
		answers.keySet()
			.stream()
			.sorted()
			.forEach(request -> cases.add(Map.of("request", request, "expected",
					request.startsWith("brief") ? "morning-brief" : "none", "note", "why")));
		Files.writeString(folder.resolve("cases.json"), JsonMapper.shared().writeValueAsString(cases));
		SkillSelector selector = new SkillSelector((messages, name, schema) -> {
			String prompt = messages.get(1).content();
			String answer = answers.entrySet()
				.stream()
				.filter(entry -> prompt.contains("<request>\n" + entry.getKey() + "\n"))
				.findFirst()
				.orElseThrow()
				.getValue();
			if (answer.equals("down")) {
				throw new ModelException(Reason.UNAVAILABLE, "No answer");
			}
			return new Reply("{\"skill\":\"" + answer + "\"}", "test/model", 1, 1, null);
		}, new SkillLibrary());
		return new SkillTriggers(selector, folder).run();
	}

	@Test
	void countsRightWrongAndFailedChoices() throws Exception {
		Score score = run(Map.of("brief 1", "morning-brief", "brief 2", "none", "brief 3", "down", "other 1", "none",
				"other 2", "morning-brief", "other 3", "unknown-skill"));

		assertThat(score).isEqualTo(new Score(2, 2, 2, 0.5, 1.0 / 3));
		assertThat(folder.resolve("report.log")).content()
			.contains("right  morning-brief | brief 1", "WRONG  morning-brief | brief 2", "chose none; case: why",
					"FAILED morning-brief | brief 3", "UNAVAILABLE", "FAILED none | other 3",
					"both answers were invalid", "should select a Skill: 1 of 3 right",
					"should select none: 1 of 3 right", "precision 0.50, recall 0.33, failed calls 2",
					"models test/model");
	}

	@Test
	void hasNoPrecisionWithoutAChosenSkill() throws Exception {
		assertThat(run(Map.of("other 1", "none"))).isEqualTo(new Score(1, 0, 0, 0, 0));
	}

	@Test
	void theLabelledRequestsAreComplete() throws Exception {
		SkillLibrary library = new SkillLibrary();
		List<String> expected = new ArrayList<>();
		for (JsonNode sample : JsonMapper.shared().readTree(Files.readString(CASES))) {
			assertThat(sample.path("request").asString()).isNotBlank();
			assertThat(sample.path("note").asString()).isNotBlank();
			expected.add(sample.path("expected").asString());
		}

		assertThat(expected).filteredOn("morning-brief"::equals).hasSizeGreaterThanOrEqualTo(10);
		assertThat(expected).filteredOn("none"::equals).hasSizeGreaterThanOrEqualTo(10);
		assertThat(expected)
			.allMatch(skill -> skill.equals(SkillSelector.NONE) || library.find(skill).isPresent());
	}

}
