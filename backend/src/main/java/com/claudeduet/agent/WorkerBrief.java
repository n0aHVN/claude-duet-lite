package com.claudeduet.agent;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudget.Limits;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolPolicy.Caller;
import tools.jackson.databind.json.JsonMapper;

/**
 * The written task of one worker. Code writes all of it; only the topic is a word of the user.
 *
 * @param input the first reads, which code runs before the model is asked
 * @param tools names of the tools that the worker may use
 * @param output what it has to return
 */
public record WorkerBrief(Caller worker, String goal, Scope scope, List<FirstRead> input, List<String> tools,
		String output, Budget budget, String stopRule) {

	/** Findings that one worker may return. */
	public static final int MAX_FINDINGS = 10;

	/** Emails about a topic. Without a topic there is a limit for each day instead. */
	static final int MAX_EMAILS = 20;

	private static final int EMAILS_OF_A_DAY = 10;

	private static final int MAX_TOPIC = 60;

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xxx");

	/**
	 * @param topic null when the user named none
	 * @param language {@code vi} or {@code en}
	 */
	public record Scope(String topic, ZonedDateTime from, ZonedDateTime to, String language) {

		public Scope {
			if (topic != null && (topic.isBlank() || topic.length() > MAX_TOPIC)) {
				throw new IllegalArgumentException("A topic has 1 to " + MAX_TOPIC + " characters");
			}
			if (!from.isBefore(to)) {
				throw new IllegalArgumentException("The period ends before it begins");
			}
			if (!List.of("vi", "en").contains(language)) {
				throw new IllegalArgumentException("Unknown language");
			}
			from = from.truncatedTo(ChronoUnit.SECONDS);
			to = to.truncatedTo(ChronoUnit.SECONDS);
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Scope[]";
		}

	}

	/** {@code day} is null when the read is not about one day. */
	public record FirstRead(String tool, Map<String, Object> arguments, LocalDate day) {

		@Override
		public String toString() {
			return "FirstRead[" + tool + ", " + day + "]";
		}

	}

	/** {@code time} is how long the orchestrator waits. */
	public record Budget(int steps, int tokens, BigDecimal costUsd, Duration time) {
	}

	private static final Budget EMAIL_BUDGET = new Budget(6, 60_000, new BigDecimal("0.012"), Duration.ofSeconds(60));

	/** The task of the Email Worker. {@code from} and {@code to} are in the zone of the user. */
	public static WorkerBrief forEmails(String topic, ZonedDateTime from, ZonedDateTime to, String language) {
		Scope scope = new Scope(topic, from, to, language);
		return new WorkerBrief(Caller.EMAIL_WORKER,
				(topic != null) ? "Find what the emails of the period say about the topic."
						: "Find what matters most in the emails of the period, about any topic.",
				scope, (topic != null) ? List.of(aboutTopic(scope)) : dayByDay(scope),
				List.of(ToolDefinitions.GMAIL_SEARCH, ToolDefinitions.GMAIL_GET),
				"At most " + MAX_FINDINGS + " findings, each with the emails that it comes from.", EMAIL_BUDGET,
				"Stop as soon as the emails that matter were read, or when a limit is reached.");
	}

	private static FirstRead aboutTopic(Scope scope) {
		Map<String, Object> arguments = period(scope.from(), scope.to());
		arguments.put("keywords", scope.topic());
		arguments.put("max_results", MAX_EMAILS);
		return new FirstRead(ToolDefinitions.GMAIL_SEARCH, arguments, null);
	}

	/** One search for each date, the newest first, so that a busy day does not hide the others. */
	private static List<FirstRead> dayByDay(Scope scope) {
		List<FirstRead> reads = new ArrayList<>();
		for (LocalDate day = scope.to().toLocalDate(); !day.isBefore(scope.from().toLocalDate()); day = day.minusDays(1)) {
			ZonedDateTime start = later(scope.from(), day.atStartOfDay(scope.from().getZone()));
			ZonedDateTime end = earlier(scope.to(), day.plusDays(1).atStartOfDay(scope.from().getZone()));
			if (start.isBefore(end)) {
				Map<String, Object> arguments = period(start, end);
				arguments.put("max_results", EMAILS_OF_A_DAY);
				reads.add(new FirstRead(ToolDefinitions.GMAIL_SEARCH, arguments, day));
			}
		}
		return List.copyOf(reads);
	}

	private static Map<String, Object> period(ZonedDateTime from, ZonedDateTime to) {
		Map<String, Object> arguments = new LinkedHashMap<>();
		arguments.put("from", from.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
		arguments.put("to", to.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
		return arguments;
	}

	private static ZonedDateTime later(ZonedDateTime one, ZonedDateTime other) {
		return one.isAfter(other) ? one : other;
	}

	private static ZonedDateTime earlier(ZonedDateTime one, ZonedDateTime other) {
		return one.isBefore(other) ? one : other;
	}

	/** The part of the budget that belongs to this worker. Its time starts now. */
	public RunBudget share(RunBudget whole) {
		return whole.share(new Limits(budget.steps(), budget.tokens(), budget.costUsd(), 2), budget.time(), worker.scope());
	}

	/** The task as the model gets it. */
	public String describe() {
		return String.join("\n", "Goal: " + goal,
				"Topic: " + ((scope.topic() != null)
						? JsonMapper.shared().writeValueAsString(scope.topic()) + " (words of the user, only a search term)" : "none"),
				"Period: " + TIME.format(scope.from()) + " to " + TIME.format(scope.to()),
				"Not part of it: anything outside the period, other sources, and any change to emails or events.",
				"Input: the items below. The program has already listed " + ((scope.topic() != null) ? "what fits the topic."
						: "the newest items of each day. You can only open them, not search for others."),
				"Tools: " + String.join(", ", tools), "Output: " + output,
				"Language of the findings: " + (scope.language().equals("vi") ? "Vietnamese" : "English"),
				"Budget: at most " + budget.steps() + " steps and " + budget.time().toSeconds() + " seconds.",
				"Stop rule: " + stopRule);
	}

}
