package com.claudeduet.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Plan and progress of each open run of the agent as a file that a new context can go on from. It holds states, labels and
 * IDs only: no question, search words, sender, subject or text. A run does not depend on it.
 */
@Component
public class ProgressFile {

	private static final Logger log = LoggerFactory.getLogger(ProgressFile.class);

	private static final String ENDING = ".json";

	public record Step(int id, String action, String doneWhen, String status) {
	}

	/** {@code items} are the source IDs by label. {@code lastStep} is the key of the newest saved step. */
	public record Progress(UUID runId, String status, List<Step> plan, Map<String, String> items, int usedSteps,
			int usedTokens, String lastStep) {

		/** Where a new context goes on. Empty when every planned step has ended. */
		public Optional<Step> nextStep() {
			return plan.stream().filter(step -> step.status().equals("OPEN")).findFirst();
		}

	}

	private final Path directory;

	private final RunStepRepository steps;

	public ProgressFile(@Value("${app.agent.progress-dir}") Path directory, RunStepRepository steps) {
		this.directory = directory;
		this.steps = steps;
	}

	public void write(UUID runId, List<Step> plan, Map<String, String> items, int usedSteps, int usedTokens) {
		String lastStep = steps.findFirstByKeyRunIdOrderByCreatedAtDesc(runId).map(step -> step.getKey().stepKey()).orElse(null);
		Progress progress = new Progress(runId, "RUNNING", plan, items, usedSteps, usedTokens, lastStep);
		try {
			Files.createDirectories(directory);
			// A stop in the middle must not leave half a file
			Path draft = directory.resolve(runId + ".tmp");
			Files.write(draft, JsonMapper.shared().writerWithDefaultPrettyPrinter().writeValueAsBytes(progress));
			Files.move(draft, file(runId), StandardCopyOption.REPLACE_EXISTING);
		}
		catch (IOException ex) {
			log.warn("The progress of a run could not be written: {}", ex.getClass().getSimpleName());
		}
	}

	public Optional<Progress> read(UUID runId) {
		try {
			return Files.exists(file(runId))
					? Optional.of(JsonMapper.shared().readValue(Files.readAllBytes(file(runId)), Progress.class))
					: Optional.empty();
		}
		catch (IOException ex) {
			log.warn("The progress of a run could not be read: {}", ex.getClass().getSimpleName());
			return Optional.empty();
		}
	}

	public void delete(UUID runId) {
		delete(file(runId));
	}

	/** Deletes the files of all other runs. */
	public void keepOnly(Collection<UUID> openRuns) {
		if (!Files.isDirectory(directory)) {
			return;
		}
		Set<String> kept = openRuns.stream().map(id -> id + ENDING).collect(Collectors.toSet());
		try (Stream<Path> files = Files.list(directory)) {
			files.filter(file -> file.toString().endsWith(ENDING) && !kept.contains(file.getFileName().toString()))
				.forEach(ProgressFile::delete);
		}
		catch (IOException ex) {
			log.warn("Old progress files could not be listed: {}", ex.getClass().getSimpleName());
		}
	}

	private Path file(UUID runId) {
		return directory.resolve(runId + ENDING);
	}

	private static void delete(Path file) {
		try {
			Files.deleteIfExists(file);
		}
		catch (IOException ex) {
			log.warn("A progress file could not be deleted: {}", ex.getClass().getSimpleName());
		}
	}

}
