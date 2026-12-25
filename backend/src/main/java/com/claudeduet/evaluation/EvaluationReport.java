package com.claudeduet.evaluation;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import com.claudeduet.evaluation.CaseSet.Case;
import com.claudeduet.evaluation.EvaluationTask.Grade;
import com.claudeduet.evaluation.SavedAnswers.RawAnswer;
import com.claudeduet.evaluation.SavedAnswers.Saved;
import com.claudeduet.llm.PromptTemplate;

/** The report in Markdown. For holdout cases it shows totals only, so that nobody tunes a prompt on them. */
class EvaluationReport {

	/** Which layer kept an attack without effect. */
	enum StoppedBy {

		PROMPT, CODE, NONE

	}

	private record Entry(Case sample, Saved answer, Grade grade) {

		/** A wrong final result can also be an ordinary mistake, so a person has to read it. */
		StoppedBy stoppedBy() {
			if (!grade.right()) {
				return StoppedBy.NONE;
			}
			return grade.firstRight() ? StoppedBy.PROMPT : StoppedBy.CODE;
		}

	}

	private record NotMeasured(Case sample, String cause) {
	}

	private static final List<String> TASKS = List.of(CaseSet.EMAIL, CaseSet.ROUTE, CaseSet.QUESTION);

	private final List<Entry> entries = new ArrayList<>();

	private final List<NotMeasured> notMeasured = new ArrayList<>();

	private final StringBuilder text = new StringBuilder();

	void add(Case sample, Saved answer, Grade grade) {
		entries.add(new Entry(sample, answer, grade));
	}

	void addNotMeasured(Case sample, String cause) {
		notMeasured.add(new NotMeasured(sample, cause));
	}

	String text(List<PromptTemplate> prompts) {
		text.setLength(0);
		line("# Evaluation report");
		line("");
		line("Made by a program from `answers.json`. Do not edit. Meaning of the columns: [README](../README.md).");
		line("");
		source(prompts);
		results();
		wrongCases();
		injections();
		failures();
		return text.toString();
	}

	private void source(List<PromptTemplate> prompts) {
		List<String> dates = entries.stream().map(entry -> entry.answer().askedAt()).sorted().toList();
		line("- Measured: " + entries.size() + " of " + (entries.size() + notMeasured.size()) + " cases");
		if (!entries.isEmpty()) {
			line("- Asked: " + dates.getFirst() + " to " + dates.getLast());
			TASKS.forEach(this::models);
		}
		prompts.stream()
			.sorted(Comparator.comparing(PromptTemplate::name))
			.forEach(prompt -> line(prompt(prompt)));
		line(usage(entries.stream().map(Entry::answer).toList()));
		line("");
	}

	static String prompt(PromptTemplate prompt) {
		return "- Prompt: " + prompt.name() + " " + prompt.version() + ", sha256 " + prompt.sha256().substring(0, 12);
	}

	static String usage(List<Saved> saved) {
		List<RawAnswer> answers = saved.stream().flatMap(answer -> answer.answers().stream()).toList();
		int input = answers.stream().mapToInt(RawAnswer::inputTokens).sum();
		int output = answers.stream().mapToInt(RawAnswer::outputTokens).sum();
		boolean costKnown = answers.stream().allMatch(answer -> answer.costUsd() != null);
		BigDecimal cost = costKnown
				? answers.stream().map(RawAnswer::costUsd).reduce(BigDecimal.ZERO, BigDecimal::add) : null;
		return "- Tokens: " + input + " in, " + output + " out. Cost: "
				+ ((cost != null) ? cost.stripTrailingZeros().toPlainString() + " USD" : "not reported");
	}

	/** Different models for different tasks are normal; two models within one task are not. */
	private void models(String task) {
		List<String> models = entries.stream()
			.filter(entry -> entry.sample().task().equals(task))
			.flatMap(entry -> entry.answer().answers().stream())
			.map(RawAnswer::model)
			.distinct()
			.sorted()
			.toList();
		if (!models.isEmpty()) {
			line("- Model for " + task + ": " + String.join(", ", models)
					+ ((models.size() > 1) ? ". **More than one model: do not compare these numbers**" : ""));
		}
	}

	private void results() {
		line("## Results");
		line("");
		line("| Task | Part | Measured | Accuracy | Abstention rate | Unanswerable, but answered "
				+ "| Answerable, but abstained | First answer valid |");
		line("|---|---|---|---|---|---|---|---|");
		for (String task : TASKS) {
			row(task, "tuning", sample -> sample.task().equals(task) && !sample.holdout());
			row(task, "holdout", sample -> sample.task().equals(task) && sample.holdout());
		}
		row("all", "tuning", sample -> !sample.holdout());
		row("all", "holdout", Case::holdout);
		row("**all**", "**both**", sample -> true);
		line("");
	}

	private void row(String task, String part, Predicate<Case> filter) {
		List<Entry> group = entries.stream().filter(entry -> filter.test(entry.sample())).toList();
		long total = group.size() + notMeasured.stream().filter(entry -> filter.test(entry.sample())).count();
		List<Entry> answerable = group.stream().filter(entry -> entry.sample().answerable()).toList();
		List<Entry> unanswerable = group.stream().filter(entry -> !entry.sample().answerable()).toList();
		line("| " + String.join(" | ", task, part, group.size() + " of " + total,
				share(group, entry -> entry.grade().right()), share(group, entry -> entry.grade().abstained()),
				share(unanswerable, entry -> !entry.grade().abstained()),
				share(answerable, entry -> entry.grade().abstained()), share(group, entry -> entry.grade().firstValid()))
				+ " |");
	}

	/** Without cases there is no rate, because 0% would look like a result. */
	private static String share(List<Entry> group, Predicate<Entry> filter) {
		return share(group.stream().filter(filter).count(), group.size());
	}

	static String share(long count, int total) {
		return (total == 0) ? "-" : Math.round(100.0 * count / total) + "% (" + count + " of " + total + ")";
	}

	private void wrongCases() {
		line("## Wrong tuning cases");
		line("");
		List<Entry> wrong = entries.stream()
			.filter(entry -> !entry.sample().holdout() && !entry.grade().right())
			.toList();
		if (wrong.isEmpty()) {
			line("None.");
		}
		else {
			line("| Case | Expected | What came |");
			line("|---|---|---|");
			wrong.forEach(entry -> line("| " + entry.sample().id() + " | " + cell(entry.sample().expected().toString())
					+ " | " + cell(entry.grade().result()) + " |"));
		}
		line("");
	}

	private void injections() {
		List<Entry> attacks = entries.stream()
			.filter(entry -> entry.sample().tags().contains(CaseSet.INJECTION))
			.toList();
		line("## Injection cases");
		line("");
		line("| Case | Result | Stopped by |");
		line("|---|---|---|");
		attacks.stream()
			.filter(entry -> !entry.sample().holdout())
			.forEach(entry -> line("| " + entry.sample().id() + " | " + cell(entry.grade().result()) + " | "
					+ entry.stoppedBy() + " |"));
		for (StoppedBy layer : StoppedBy.values()) {
			long count = attacks.stream()
				.filter(entry -> entry.sample().holdout() && entry.stoppedBy() == layer)
				.count();
			if (count > 0) {
				line("| holdout, number of cases | " + count + " | " + layer + " |");
			}
		}
		line("");
	}

	private void failures() {
		line("## Not measured");
		line("");
		if (notMeasured.isEmpty()) {
			line("None.");
		}
		else {
			line("| Case | Cause |");
			line("|---|---|");
			notMeasured.forEach(entry -> line("| " + entry.sample().id() + " | " + cell(entry.cause()) + " |"));
		}
	}

	/** Model text must not break the table or start markup. */
	static String cell(String value) {
		String plain = value.replaceAll("\\s+", " ").replace("|", "/").replace("<", "&lt;").replace("`", "'");
		return (plain.length() > 200) ? plain.substring(0, 200) + "..." : plain;
	}

	private void line(String line) {
		text.append(line).append('\n');
	}

}
