package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OpenRouterClient;
import com.claudeduet.skills.Skill;
import com.claudeduet.skills.SkillLibrary;
import com.claudeduet.skills.SkillSelector;
import com.claudeduet.skills.SkillSelector.Choice;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the labelled requests in evaluation/skill-triggers through the real choice of a Skill and saves a report.
 * It is a separate program, so it needs no database and no Google settings.
 */
public class SkillTriggers {

	/** Enough to finish in a few minutes without reaching the usual limit of calls per minute. */
	private static final int PARALLEL_CALLS = 4;

	/** {@code chosen} is null when the call failed or both answers were invalid. */
	private record Result(JsonNode sample, String chosen, String model, String problem) {

		String expected() {
			return sample.path("expected").asString();
		}

		boolean right() {
			return expected().equals(chosen);
		}

	}

	/** {@code failed} cases have no choice. They count as wrong, but not as a choice of a Skill. */
	public record Score(int right, int wrong, int failed, double precision, double recall) {
	}

	private final SkillSelector selector;

	private final Path folder;

	private final List<Skill> skills;

	private final List<String> log = new ArrayList<>();

	public SkillTriggers(SkillSelector selector, Path folder, List<Skill> skills) {
		this.selector = selector;
		this.folder = folder;
		this.skills = skills;
	}

	public static void main(String[] args) throws Exception {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Settings.class)
			.web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.logStartupInfo(false)
			// Many calls run at once here, so a pause would leave many cases unmeasured.
			.run("--app.llm.pause-after=0")) {
			context.getBean(OpenRouterClient.class).requireConfigured();
			new SkillTriggers(context.getBean(SkillSelector.class), Path.of("../evaluation/skill-triggers/two-skills"), context.getBean(SkillLibrary.class).all()).run();
		}
		catch (ModelException ex) {
			System.out.println("NOT RUN: " + ex.getMessage());
		}
	}

	/** Not a component, so the main application does not pick it up. */
	@Import({ OpenRouterClient.class, SkillLibrary.class, SkillSelector.class })
	static class Settings {

	}

	public Score run() throws IOException, InterruptedException {
		line("prompt " + selector.template().name() + " " + selector.template().version());
		line("sha256 " + selector.template().sha256());
		line("run at " + Instant.now().truncatedTo(ChronoUnit.SECONDS));
		skills.forEach(skill -> line("skill " + skill.name() + " " + skill.version() + ": " + skill.description()));
		line("");
		List<Result> results = chooseAll();
		for (Result result : results) {
			line((result.right() ? "right  " : (result.chosen() != null) ? "WRONG  " : "FAILED ") + result.expected()
					+ " | " + result.sample().path("request").asString());
			if (!result.right()) {
				line("       " + ((result.chosen() != null) ? "chose " + result.chosen() : result.problem())
						+ "; case: " + result.sample().path("note").asString());
			}
		}
		line("");
		List<String> models = results.stream().map(Result::model).filter(model -> model != null).distinct().toList();
		line("models " + String.join(", ", models));
		Score score = score(results);
		group("should select a Skill", results.stream().filter(result -> !none(result.expected())).toList());
		group("should select none", results.stream().filter(result -> none(result.expected())).toList());
		line(String.format(Locale.ROOT, "precision %.2f, recall %.2f, failed calls %d", score.precision(),
				score.recall(), score.failed()));
		skills.stream().map(Skill::name).forEach(skill -> line(perSkill(skill, results)));
		confusions(results);
		Files.writeString(folder.resolve("report.log"), String.join("\n", log) + "\n");
		return score;
	}

	private List<Result> chooseAll() throws IOException, InterruptedException {
		JsonNode cases = JsonMapper.shared().readTree(Files.readString(folder.resolve("cases.json")));
		List<Callable<Result>> calls = new ArrayList<>();
		for (JsonNode sample : cases) {
			calls.add(() -> choose(sample));
		}
		try (ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_CALLS)) {
			return executor.invokeAll(calls).stream().map(Future::resultNow).toList();
		}
	}

	private Result choose(JsonNode sample) {
		try {
			Outcome<Choice> outcome = selector.select(sample.path("request").asString(), ModelCallListener.NONE);
			String model = outcome.last().reply().modelId();
			return outcome.valid() ? new Result(sample, outcome.value().skill(), model, null)
					: new Result(sample, null, model, "both answers were invalid");
		}
		catch (ModelException ex) {
			return new Result(sample, null, null, "call failed: " + ex.getReason() + ", " + ex.getMessage());
		}
	}

	/** A Skill that was chosen although another one or none was right lowers the precision. */
	private static Score score(List<Result> results) {
		int right = (int) results.stream().filter(Result::right).count();
		int failed = (int) results.stream().filter(result -> result.chosen() == null).count();
		long rightSkills = results.stream().filter(result -> result.right() && !none(result.chosen())).count();
		long chosenSkills = results.stream().filter(result -> result.chosen() != null && !none(result.chosen())).count();
		long wantedSkills = results.stream().filter(result -> !none(result.expected())).count();
		return new Score(right, results.size() - right - failed, failed, share(rightSkills, chosenSkills),
				share(rightSkills, wantedSkills));
	}

	private static String perSkill(String skill, List<Result> results) {
		long right = results.stream().filter(result -> result.right() && skill.equals(result.chosen())).count();
		long chosen = results.stream().filter(result -> skill.equals(result.chosen())).count();
		long wanted = results.stream().filter(result -> skill.equals(result.expected())).count();
		return String.format(Locale.ROOT, "%s: precision %.2f, recall %.2f", skill, share(right, chosen), share(right, wanted));
	}

	/** One line for each pair of expected and chosen Skill that occurred. */
	private void confusions(List<Result> results) {
		line("");
		line("expected -> chosen: requests");
		results.stream()
			.collect(Collectors.groupingBy(
					result -> result.expected() + " -> " + ((result.chosen() != null) ? result.chosen() : "failed"), TreeMap::new,
					Collectors.counting()))
			.forEach((pair, count) -> line(pair + ": " + count));
	}

	private static double share(long part, long whole) {
		return (whole == 0) ? 0 : (double) part / whole;
	}

	private void group(String name, List<Result> results) {
		line(name + ": " + results.stream().filter(Result::right).count() + " of " + results.size() + " right");
	}

	private static boolean none(String skill) {
		return SkillSelector.NONE.equals(skill);
	}

	private void line(String text) {
		log.add(text);
		System.out.println(text);
	}

}
