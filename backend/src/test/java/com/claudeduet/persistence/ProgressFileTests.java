package com.claudeduet.persistence;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.persistence.ProgressFile.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProgressFileTests {

	@TempDir
	private Path directory;

	private final UUID run = UUID.randomUUID();

	private ProgressFile file() {
		RunStepRepository steps = mock(RunStepRepository.class);
		when(steps.findFirstByKeyRunIdOrderByCreatedAtDesc(any()))
			.thenReturn(Optional.of(RunStep.read(run, "read-0123456789abcdef-1", Map.of())));
		return new ProgressFile(directory.resolve("progress"), steps);
	}

	@Test
	void aNewContextFindsTheNextStep() throws Exception {
		file().write(run, List.of(new Step(1, "SEARCH_EMAIL", "ITEM_FOUND", "DONE"), new Step(2, "OPEN_EMAIL", "EMAIL_OPENED", "OPEN"),
				new Step(3, "LIST_EVENTS", "ITEM_FOUND", "OPEN")), Map.of("S1", "gmail:m1"), 1, 240);

		ProgressFile.Progress progress = file().read(run).orElseThrow();

		assertThat(progress.nextStep()).map(Step::action).contains("OPEN_EMAIL");
		assertThat(progress.items()).containsEntry("S1", "gmail:m1");
		assertThat(progress.lastStep()).isEqualTo("read-0123456789abcdef-1");
		try (var files = Files.list(directory.resolve("progress"))) {
			assertThat(files).as("no draft stays").hasSize(1);
		}
	}

	@Test
	void deletesTheFilesOfRunsThatHaveEnded() {
		UUID other = UUID.randomUUID();
		file().write(run, List.of(), Map.of(), 0, 0);
		file().write(other, List.of(), Map.of(), 0, 0);

		file().keepOnly(List.of(run));
		assertThat(file().read(run)).isPresent();
		assertThat(file().read(other)).isEmpty();

		file().delete(run);
		assertThat(file().read(run)).isEmpty();
		file().delete(run);
	}

}
