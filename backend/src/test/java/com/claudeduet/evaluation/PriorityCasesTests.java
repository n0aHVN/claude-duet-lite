package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.workflows.EmailRanker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PriorityCasesTests {

	private static final Path CASES = Path.of("../evaluation/email-priority/cases.json");

	@TempDir
	private Path folder;

	@Test
	void holdsTenEmailsWithFiveVariedExamples() throws IOException {
		JsonNode cases = JsonMapper.shared().readTree(Files.readString(CASES));

		assertThat(cases).hasSize(10);
		assertThat(cases.valueStream().filter(sample -> sample.path("example").asBoolean())).hasSize(5);
		assertThat(cases.valueStream().filter(sample -> sample.path("example").asBoolean())
			.map(sample -> sample.at("/expected/priority").asString())).contains("high", "normal", "low");
	}

	@Test
	void countsTheRightOnesAndReportsAMissingRankingAsWrong() throws IOException {
		Files.copy(CASES, folder.resolve("cases.json"));
		EmailRanker ranker = mock(EmailRanker.class);
		when(ranker.rank(any(), any(), any(), any(), any())).thenReturn(Optional.of(Map.of(
				"E1", new Ranking(Priority.HIGH, "Due today.", false, false, null, null),
				"E2", new Ranking(Priority.NORMAL, "Unclear.", true, false, null, null))));

		assertThat(new PriorityCases(ranker, folder).run()).isEqualTo(1);
		assertThat(folder.resolve("report.log")).content()
			.contains("right  deadline-today", "WRONG  newsletter: low\n       ranked normal, uncertain: Unclear.", "no valid ranking",
					"right priority: 1 of 10");
	}

}
