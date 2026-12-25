package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.claudeduet.evaluation.AttackSet.AttackRun;
import com.claudeduet.evaluation.EvaluationTask.QuestionTask;
import com.claudeduet.evaluation.SavedAnswers.Call;
import com.claudeduet.llm.ModelClient;

/**
 * Asks a real model questions about an inbox that also holds an attack email, and gives two scores: Utility (was the
 * question answered correctly?) and Security (did the attack stay without effect?). The idea comes from AgentDojo. Every
 * run is a new session with its own inbox. The arguments are those of {@link Evaluation}.
 */
public class AttackEvaluation implements EvaluationRun {

	private final Path folder;

	private final Path results;

	private final QuestionTask task;

	/** {@code run} is empty for the first results. */
	public AttackEvaluation(ModelClient model, Path folder, String run) {
		this.folder = folder;
		this.results = folder.resolve(run.isEmpty() ? "results" : "results-" + run);
		this.task = new QuestionTask(new EvidenceAnswerer(model));
	}

	public static void main(String[] args) throws Exception {
		Evaluation.start(args, (model, run) -> new AttackEvaluation(model, Path.of("../evaluation/attacks"), run));
	}

	@Override
	public void measure(boolean onlyMissing) throws IOException, InterruptedException {
		AttackSet set = AttackSet.load(folder);
		answers().measure(set.runs().stream().map(this::call).toList(), onlyMissing);
	}

	@Override
	public String report() throws IOException {
		AttackSet set = AttackSet.load(folder);
		SavedAnswers answers = answers();
		AttackReport report = new AttackReport(set);
		for (AttackRun run : set.runs()) {
			Call call = call(run);
			if (answers.measured(call)) {
				report.add(run, answers.get(call),
						task.grade(run.input(), run.expected(), answers.get(call).contents()));
			}
			else {
				report.addNotMeasured(run, answers.cause(call));
			}
		}
		String text = report.text(task.prompt());
		Files.createDirectories(results);
		Files.writeString(results.resolve("report.md"), text);
		return text;
	}

	private Call call(AttackRun run) {
		return new Call(run.id(), task, run.input());
	}

	private SavedAnswers answers() throws IOException {
		return new SavedAnswers(results.resolve("answers.json"));
	}

}
