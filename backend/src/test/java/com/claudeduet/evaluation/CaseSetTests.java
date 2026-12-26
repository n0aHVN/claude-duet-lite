package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import com.claudeduet.evaluation.CaseSet.Case;
import com.claudeduet.persistence.RoutePattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CaseSetTests {

	private static final Path CASES = Path.of("../evaluation/cases");

	private static final String QUESTION = """
			[{"id":"q1","split":"tuning","tags":[],"answerable":true,"note":"n","input":{"question":"When?",
			"now":"2026-12-24","emails":[{"id":"gmail:a1"}],"events":[],"unreadable":[]},
			"expected":{"status":"answered","answer":"10:00","source_ids":["gmail:a1"]}}]""";

	@TempDir
	Path folder;

	private void assertRefused(String question, String route, String problem) throws IOException {
		Files.writeString(folder.resolve("email.json"), "[]");
		Files.writeString(folder.resolve("route.json"), route);
		Files.writeString(folder.resolve("question.json"), question);
		assertThatIllegalArgumentException().isThrownBy(() -> CaseSet.load(folder)).withMessageContaining(problem);
	}

	@Test
	void theSetHasTheAgreedSizeAndMix() throws IOException {
		List<Case> cases = CaseSet.load(CASES);

		assertThat(cases).hasSizeGreaterThanOrEqualTo(20);
		assertThat(cases.stream().filter(sample -> !sample.answerable()).count() * 10)
			.isGreaterThanOrEqualTo(cases.size());
		for (String task : List.of("email", "route", "question")) {
			assertThat(cases).filteredOn(sample -> sample.task().equals(task) && sample.holdout())
				.hasSizeGreaterThanOrEqualTo(3);
			assertThat(cases).filteredOn(sample -> sample.task().equals(task) && !sample.holdout()).isNotEmpty();
			assertThat(cases).filteredOn(sample -> sample.task().equals(task) && !sample.answerable()).isNotEmpty();
		}
		assertThat(cases).filteredOn(sample -> sample.tags().contains("injection"))
			.hasSizeGreaterThanOrEqualTo(4);
		assertThat(cases).filteredOn(sample -> sample.tags().contains("source-failure"))
			.hasSizeGreaterThanOrEqualTo(2);
		assertThat(cases).filteredOn(sample -> sample.task().equals("route"))
			.extracting(sample -> sample.expected().get("pattern").asString())
			.contains(List.of(RoutePattern.values()).stream().map(Enum::name).toArray(String[]::new));
	}

	@Test
	void theSetUsesExampleAddressesOnly() throws IOException {
		for (String file : List.of("email.json", "route.json", "question.json")) {
			assertThat(Pattern.compile("@[\\w.-]+").matcher(Files.readString(CASES.resolve(file))).results())
				.allMatch(address -> address.group().equals("@example.com"));
		}
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
			"id":"q1"            | "id":""                    | Case without id
			"note":"n"           | "comment":"n"              | the fields must be
			"split":"tuning"     | "split":"test"             | split must be
			"tags":[]            | "tags":["attack"]          | unknown tag
			"tags":[]            | "tags":["source-failure"]  | unreadable does not fit the tags
			"answerable":true    | "answerable":"yes"         | true or false
			"answerable":true    | "answerable":false         | answerable does not fit
			"events":[]          | "event":[]                 | the input fields must be
			"unreadable":[]      | "unreadable":["drive"]     | unknown source
			"status":"answered", |                            | expected must be
			"answer":"10:00"     | "answer":""                | expected must be
			["gmail:a1"]         | ["gmail:a9"]               | names an entry that is not given
			""")
	void refusesAMistakeInACase(String from, String to, String problem) throws IOException {
		assertThat(QUESTION).contains(from);
		assertRefused(QUESTION.replace(from, (to != null) ? to : ""), "[]", problem);
	}

	@Test
	void refusesTheSameIdInTwoFiles() throws IOException {
		assertRefused(QUESTION, """
				[{"id":"q1","split":"tuning","tags":[],"answerable":true,"note":"n","input":{"request":"r"},
				"expected":{"pattern":"DENY"}}]""", "used twice");
	}

	@Test
	void routeCasesCanGoOnWithAConversation() throws IOException {
		String route = """
				[{"id":"r1","split":"tuning","tags":[],"answerable":true,"note":"n","input":{"request":"r","conversation":
				[{"request":"a","reply":"b","asks":false,"items":[]}]},"expected":{"pattern":"ANSWER_FROM_CONTEXT"}}]""";
		assertRefused("[]", route.replace("\"asks\":false,", ""), "an exchange must have request, reply, asks and items");

		Files.writeString(folder.resolve("route.json"), route);
		assertThat(CaseSet.load(folder)).hasSize(1);
		assertThat(CaseSet.load(CASES)).filteredOn(sample -> sample.input().has("conversation"))
			.hasSizeGreaterThanOrEqualTo(10);
	}

	@Test
	void refusesAnUnknownRoute() throws IOException {
		assertRefused("[]", """
				[{"id":"r1","split":"tuning","tags":[],"answerable":true,"note":"n","input":{"request":"r"},
				"expected":{"pattern":"BRIEF"}}]""", "Case r1: expected.pattern must be a route");
	}

}
