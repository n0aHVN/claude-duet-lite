package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.claudeduet.llm.EmailAnalyzer;
import com.claudeduet.llm.ModelClient.Reply;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class PromptSamplesTests {

	private static final String VALID = """
			{"evidence_quote":"Họp 10:00","status":"ok","reason":"r","priority":"low","summary":"s","action":"none",
			"meeting":{"announced":false,"title":"unknown","date":"unknown","start_time":"unknown",
			"end_time":"unknown","time_zone":"unknown"}}""";

	@TempDir
	Path folder;

	@BeforeEach
	void addEmail() throws IOException {
		Files.createDirectories(folder.resolve("emails"));
		Files.writeString(folder.resolve("emails/01-test.json"), """
				{"from":"lan@example.com","subject":"Họp 10:00","body":"Mai nhé",
				"received_at":"2026-12-24T08:30:00+07:00[Asia/Ho_Chi_Minh]",
				"expected":{"priority":"low","meeting.announced":"true"}}""");
	}

	private PromptSamples answering(String answer) {
		return new PromptSamples(new EmailAnalyzer((messages, name, schema) -> new Reply(answer, "test/model", 1, 1, null)),
				folder);
	}

	@Test
	void savesValidOutputsAndShowsWrongValues() throws IOException {
		assertThat(answering(VALID).run()).isEqualTo(1);

		assertThat(folder.resolve("outputs/01-test.json")).content().contains("\"evidence_quote\"");
		assertThat(folder.resolve("validator.log")).content()
			.contains("sha256 ", "PASS json, schema, rules", "match    priority = low",
					"MISMATCH meeting.announced = false, expected true", "1 of 1 outputs valid");
		assertThat(answering("unused").check()).isEqualTo(1);
	}

	@Test
	void neverSavesAnInvalidAnswerAsAnOutput() throws IOException {
		answering(VALID).run();

		assertThat(answering("sorry").run()).isZero();

		assertThat(folder.resolve("outputs/01-test.json")).doesNotExist();
		assertThat(folder.resolve("outputs/01-test.invalid.txt")).content().isEqualTo("sorry");
		assertThat(folder.resolve("validator.log")).content().contains("FAIL at json", "0 of 1 outputs valid");
	}

}
