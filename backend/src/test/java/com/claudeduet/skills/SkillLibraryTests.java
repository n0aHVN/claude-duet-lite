package com.claudeduet.skills;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class SkillLibraryTests {

	private static final String VALID = """
			---
			name: my-skill
			description: Does one thing. Use when asked.
			metadata:
			  version: "2"
			  owner: Team
			  scope: One thing
			  required-tools: gmail_search_messages calendar_list_events
			---
			# Text
			See [details](references/details.md).
			""";

	@TempDir
	Path folder;

	private void write(String skill, String file, String content) throws IOException {
		Path path = folder.resolve("skills").resolve(skill).resolve(file);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
		// Every Skill needs one
		Files.writeString(folder.resolve("skills").resolve(skill).resolve("CHANGELOG.md"), "Changes");
	}

	private SkillLibrary load() {
		return new SkillLibrary(folder.toUri() + "skills/");
	}

	private void assertRefused(String problem) {
		assertThatExceptionOfType(IllegalStateException.class).isThrownBy(this::load).withMessageContaining(problem);
	}

	@Test
	void theMorningBriefIsValidAndComplete() {
		SkillLibrary library = new SkillLibrary();
		Skill skill = library.find("morning-brief").orElseThrow();

		assertThat(library.all()).extracting(Skill::name).containsExactly("meeting-investigation", "morning-brief");
		assertThat(library.all()).allSatisfy(one -> {
			assertThat(one.description()).contains("Use when", "Do not use");
			assertThat(one.owner()).isNotBlank();
			assertThat(one.scope()).isNotBlank();
			assertThat(library.file(one, "CHANGELOG.md")).isEmpty();
		});
		assertThat(library.linkedFiles(skill)).containsExactly("references/priority-rubric.md", "references/output-format.md");
		assertThat(skill.requiredTools()).containsExactly("gmail_search_messages", "gmail_get_message",
				"calendar_list_events");
		assertThat(skill.description()).contains("Use when", "Do not use");
		assertThat(library.mainText(skill).content()).contains("## Rules", "## Steps", "## When data is missing")
			.doesNotContain("required-tools");
		assertThat(library.mainText(skill).lines()).isLessThan(500);
		assertThat(library.file(skill, "references/priority-rubric.md").orElseThrow().content()).contains("**High**");
		assertThat(library.file(skill, "references/output-format.md")).isPresent();
	}

	@Test
	void readsHeaderTextAndFiles() throws IOException {
		write("my-skill", "SKILL.md", VALID.replace("\n", "\r\n"));
		write("my-skill", "references/details.md", "Details");

		SkillLibrary library = load();

		Skill skill = library.find("my-skill").orElseThrow();
		assertThat(skill.version()).isEqualTo("2");
		assertThat(library.mainText(skill).content()).startsWith("# Text");
		assertThat(library.file(skill, "references/details.md").orElseThrow().content()).isEqualTo("Details");
		assertThat(library.find("other")).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "SKILL.md", "references/other.md", "../other/SKILL.md", "references/../SKILL.md", "" })
	void givesOutOnlyTheExtraFilesOfTheSkill(String file) throws IOException {
		write("my-skill", "SKILL.md", VALID);
		write("my-skill", "references/details.md", "Details");
		write("other", "SKILL.md", VALID.replace("my-skill", "other").replace("[details](references/details.md)", ""));

		SkillLibrary library = load();

		assertThat(library.file(library.find("my-skill").orElseThrow(), file)).isEmpty();
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			name: my-skill                                  | name: other-skill    | the name must
			name: my-skill                                  | x: y                 | the name must
			description: Does one thing. Use when asked.    | x: y                 | the description must
			version: "2"                                    | x: y                 | metadata.version is missing
			owner: Team                                     | x: y                 | metadata.owner or metadata.scope is missing
			scope: One thing                                | x: y                 | metadata.owner or metadata.scope is missing
			gmail_search_messages                           | gmail_send_message   | unknown tool gmail_send_message
			details.md                                      | missing.md           | references/missing.md is missing
			name: my-skill                                  | name: [              | not valid YAML
			""")
	void refusesAMistakeInTheFile(String from, String to, String problem) throws IOException {
		assertThat(VALID).contains(from);
		write("my-skill", "SKILL.md", VALID.replace(from, to));
		write("my-skill", "references/details.md", "Details");

		assertRefused("Skill my-skill: " + ("missing.md".equals(to) ? "the linked file " : ""));
		assertRefused(problem);
	}

	@ParameterizedTest
	@ValueSource(strings = { "My-Skill", "my--skill", "-skill", "skill-", "my_skill" })
	void refusesABadName(String name) throws IOException {
		write(name, "SKILL.md", VALID.replace("my-skill", name).replace("[details](references/details.md)", ""));

		assertRefused("the name must");
	}

	@Test
	void refusesTooLongValues() throws IOException {
		String plain = VALID.replace("[details](references/details.md)", "");
		String longName = "a".repeat(65);
		write(longName, "SKILL.md", plain.replace("my-skill", longName));
		assertRefused("the name must");
		Files.delete(folder.resolve("skills").resolve(longName).resolve("SKILL.md"));
		Files.delete(folder.resolve("skills").resolve(longName).resolve("CHANGELOG.md"));
		Files.delete(folder.resolve("skills").resolve(longName));

		write("my-skill", "SKILL.md", plain.replace("Does one thing.", "x".repeat(1025)));
		assertRefused("the description must");

		write("my-skill", "SKILL.md", plain + "line\n".repeat(500));
		assertRefused("fewer than 500 lines");
	}

	@Test
	void refusesASkillWithoutAListOfItsChanges() throws IOException {
		write("my-skill", "SKILL.md", VALID.replace("[details](references/details.md)", ""));
		Files.delete(folder.resolve("skills").resolve("my-skill").resolve("CHANGELOG.md"));

		assertRefused("CHANGELOG.md is missing");
	}

	@Test
	void refusesAnEmptyOrMissingText() throws IOException {
		assertRefused("No Skill found");

		write("my-skill", "references/details.md", "Details");
		assertRefused("SKILL.md is missing");

		write("my-skill", "SKILL.md", "No header");
		assertRefused("must start with a header");

		write("my-skill", "SKILL.md", VALID.substring(0, VALID.indexOf("# Text")));
		assertRefused("must not be empty");
	}

}
