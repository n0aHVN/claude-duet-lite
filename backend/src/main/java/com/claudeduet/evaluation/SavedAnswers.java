package com.claudeduet.evaluation;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import tools.jackson.databind.json.JsonMapper;

/**
 * The raw answers of one run in one file. Grading reads this file only, so the same answers always give the same
 * report, and a run can continue where an earlier one stopped.
 */
class SavedAnswers {

	private static final int PARALLEL_CALLS = 4;

	/** One input for the model. {@code id} is the name of its saved answer. */
	record Call(String id, EvaluationTask task, JsonNode input) {

		/** Changes with the prompt and the input, but not with the label. */
		private String fingerprint() {
			String text = task.prompt().sha256() + "\n" + input;
			try {
				return HexFormat.of()
					.formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
			}
			catch (NoSuchAlgorithmException ex) {
				throw new IllegalStateException(ex);
			}
		}

	}

	/** One raw answer of the model. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record RawAnswer(String content, String model, int inputTokens, int outputTokens, BigDecimal costUsd) {
	}

	/**
	 * What came back for one call. {@code fingerprint} identifies the prompt and the input, so an answer to an older
	 * version is never graded. {@code failure} is set instead of answers when the call failed.
	 */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Saved(@JsonProperty("case") String id, String fingerprint, String askedAt, List<RawAnswer> answers,
			String failure) {

		List<String> contents() {
			return answers.stream().map(RawAnswer::content).toList();
		}

	}

	private final Path file;

	private final Map<String, Saved> saved = new TreeMap<>();

	SavedAnswers(Path file) throws IOException {
		this.file = file;
		if (Files.exists(file)) {
			for (Saved answer : JsonMapper.shared().readValue(Files.readString(file), Saved[].class)) {
				saved.put(answer.id(), answer);
			}
		}
	}

	/** Calls the model for every input, or only for those that are not measured. Saves after each one. */
	void measure(List<Call> calls, boolean onlyMissing) throws InterruptedException {
		List<Callable<Void>> open = new ArrayList<>();
		for (Call call : calls) {
			if (!onlyMissing || !measured(call)) {
				open.add(() -> {
					save(ask(call));
					return null;
				});
			}
		}
		try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_CALLS)) {
			for (Future<Void> call : executor.invokeAll(open)) {
				call.resultNow();
			}
		}
	}

	boolean measured(Call call) {
		Saved answer = saved.get(call.id());
		return answer != null && answer.failure() == null && answer.fingerprint().equals(call.fingerprint());
	}

	/** Only for a call that is {@link #measured}. */
	Saved get(Call call) {
		return saved.get(call.id());
	}

	/** Says why a call is not {@link #measured}. */
	String cause(Call call) {
		Saved answer = saved.get(call.id());
		boolean failed = answer != null && answer.failure() != null && answer.fingerprint().equals(call.fingerprint());
		return failed ? answer.failure() : "no answer for this prompt and input";
	}

	private static Saved ask(Call call) {
		String now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
		try {
			Outcome<?> outcome = call.task().run(call.input());
			List<RawAnswer> answers = outcome.attempts().stream().map(attempt -> raw(attempt.reply())).toList();
			return new Saved(call.id(), call.fingerprint(), now, answers, null);
		}
		catch (ModelException ex) {
			return new Saved(call.id(), call.fingerprint(), now, List.of(), ex.getReason() + ": " + ex.getMessage());
		}
	}

	private static RawAnswer raw(Reply reply) {
		return new RawAnswer(reply.content(), reply.modelId(), reply.inputTokens(), reply.outputTokens(),
				reply.costUsd());
	}

	private synchronized void save(Saved answer) throws IOException {
		saved.put(answer.id(), answer);
		Files.createDirectories(file.getParent());
		Files.writeString(file, JsonMapper.shared()
			.writerWithDefaultPrettyPrinter()
			.writeValueAsString(saved.values())
			.replace("\r\n", "\n") + "\n");
	}

}
