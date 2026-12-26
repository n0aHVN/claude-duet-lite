package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import com.claudeduet.evaluation.CaseSet.Case;
import com.claudeduet.evaluation.SavedAnswers.Call;
import com.claudeduet.evaluation.SavedAnswers.Saved;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OpenRouterClient;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;

/**
 * Runs the labelled cases with a real model, saves the raw answers and makes the report from them. With "continue" it
 * calls the model only for cases that are not measured yet, with "grade" for none. Another word is the name of the run
 * and gets its own folder, so that different models can be compared. It is a separate program, so it needs no database
 * and no Google settings.
 */
public class Evaluation implements EvaluationRun {

	private final Path folder;

	private final Path results;

	private final Map<String, EvaluationTask> tasks;

	/** {@code run} is empty for the baseline. */
	public Evaluation(ModelClient model, Path folder, String run) {
		this.folder = folder;
		this.results = folder.resolve(run.isEmpty() ? "baseline" : "baseline-" + run);
		this.tasks = EvaluationTask.all(model);
	}

	public static void main(String[] args) throws Exception {
		start(args, (model, run) -> new Evaluation(model, Path.of("../evaluation"), run));
	}

	/** {@code program} makes the run from the model and the name of the run. */
	static void start(String[] args, BiFunction<ModelClient, String, EvaluationRun> program) throws Exception {
		List<String> arguments = List.of(args);
		String run = runName(arguments);
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Settings.class)
			.web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.logStartupInfo(false)
			// Many calls run at once here, so a pause would leave many cases unmeasured.
			.run("--app.llm.pause-after=0")) {
			OpenRouterClient model = context.getBean(OpenRouterClient.class);
			EvaluationRun evaluation = program.apply(model, run);
			if (!arguments.contains("grade")) {
				model.requireConfigured();
				evaluation.measure(arguments.contains("continue"));
			}
			System.out.println(evaluation.report());
		}
		catch (ModelException ex) {
			System.out.println("NOT RUN: " + ex.getMessage());
		}
	}

	/** Letters, digits and hyphens only, so a name cannot lead to another folder. */
	static String runName(List<String> arguments) {
		List<String> names = arguments.stream().filter(word -> !List.of("continue", "grade").contains(word)).toList();
		if (names.size() > 1 || !names.stream().allMatch(name -> name.matches("[a-z0-9-]{1,30}"))) {
			throw new IllegalArgumentException("Give at most one run name, with a-z, 0-9 and - only: " + names);
		}
		return names.isEmpty() ? "" : names.getFirst();
	}

	/** Not a component, so the main application does not pick it up. */
	@Import(OpenRouterClient.class)
	static class Settings {

	}

	@Override
	public void measure(boolean onlyMissing) throws IOException, InterruptedException {
		List<Case> cases = CaseSet.load(folder.resolve("cases"));
		answers().measure(cases.stream().map(this::call).toList(), onlyMissing);
	}

	@Override
	public String report() throws IOException {
		List<Case> cases = CaseSet.load(folder.resolve("cases"));
		SavedAnswers answers = answers();
		EvaluationReport report = new EvaluationReport();
		for (Case sample : cases) {
			Call call = call(sample);
			if (answers.measured(call)) {
				Saved answer = answers.get(call);
				report.add(sample, answer,
						call.task().grade(sample.input(), sample.expected(), answer.contents()));
			}
			else {
				report.addNotMeasured(sample, answers.cause(call));
			}
		}
		String text = report.text(tasks.values().stream().map(EvaluationTask::prompt).toList());
		Files.createDirectories(results);
		Files.writeString(results.resolve("report.md"), text);
		return text;
	}

	private Call call(Case sample) {
		return new Call(sample.id(), tasks.get(sample.task()), sample.input());
	}

	private SavedAnswers answers() throws IOException {
		return new SavedAnswers(results.resolve("answers.json"));
	}

}
