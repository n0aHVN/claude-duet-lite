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

	/** Findings that the Email Worker may return. */
	static final int MAX_FINDINGS = 10;

	/** More for events: one that is left out cannot be compared with the emails. */
	static final int MAX_CALENDAR_FINDINGS = 30;

	/** Emails about a topic. Without a topic there is a limit for each day instead. */
	static final int MAX_EMAILS = 20;

	/** Events of the whole period, with or without a topic. */
	static final int MAX_EVENTS = 50;

	private static final int EMAILS_OF_A_DAY = 10;

	/** The most that one call of the tool gives. */
	private static final int EVENTS_OF_A_DAY = 20;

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

	private static final Budget CALENDAR_BUDGET = new Budget(3, 20_000, new BigDecimal("0.004"), Duration.ofSeconds(60));

	/** The task of the Email Worker. {@code from} and {@code to} are in the zone of the user. */
	public static WorkerBrief forEmails(String topic, ZonedDateTime from, ZonedDateTime to, String language) {
		Scope scope = new Scope(topic, from, to, language);
		return new WorkerBrief(Caller.EMAIL_WORKER,
				(topic != null) ? "Find what the emails of the period say about the topic."
						: "Find what matters most in the emails of the period, about any topic.",
				scope, (topic != null) ? List.of(aboutTopic(scope))
						: dayByDay(scope, ToolDefinitions.GMAIL_SEARCH, EMAILS_OF_A_DAY).reversed(),
				List.of(ToolDefinitions.GMAIL_SEARCH, ToolDefinitions.GMAIL_GET),
				"At most " + MAX_FINDINGS + " findings, each with the emails that it comes from.", EMAIL_BUDGET,
				"Stop as soon as the emails that matter were read, or when a limit is reached.");
	}

	/** The task of the Calendar Worker. The tool cannot search for words, so every day is listed also for a topic. */
	public static WorkerBrief forEvents(String topic, ZonedDateTime from, ZonedDateTime to, String language) {
		Scope scope = new Scope(topic, from, to, language);
		return new WorkerBrief(Caller.CALENDAR_WORKER,
				(topic != null) ? "Find what the events of the period say about the topic. Leave out events about other things."
						: "Find what matters most in the events of the period, about any topic.",
				scope, dayByDay(scope, ToolDefinitions.CALENDAR_LIST, EVENTS_OF_A_DAY), List.of(ToolDefinitions.CALENDAR_LIST),
				"At most " + MAX_CALENDAR_FINDINGS + " findings, each about one event.", CALENDAR_BUDGET,
				"Stop as soon as the days with more events were read, or when a limit is reached.");
	}

	int maxFindings() {
		return (worker == Caller.CALENDAR_WORKER) ? MAX_CALENDAR_FINDINGS : MAX_FINDINGS;
	}

	/** Whether the first reads show everything of the period, not only what fits the topic. */
	boolean listsEverything() {
		return worker == Caller.CALENDAR_WORKER || scope.topic() == null;
	}

	private static FirstRead aboutTopic(Scope scope) {
		Map<String, Object> arguments = period(scope.from(), scope.to());
		arguments.put("keywords", scope.topic());
		arguments.put("max_results", MAX_EMAILS);
		return new FirstRead(ToolDefinitions.GMAIL_SEARCH, arguments, null);
	}

	/** One read for each date, the earliest first, so that a busy day does not hide the others. */
	private static List<FirstRead> dayByDay(Scope scope, String tool, int most) {
		List<FirstRead> reads = new ArrayList<>();
		for (LocalDate day = scope.from().toLocalDate(); !day.isAfter(scope.to().toLocalDate()); day = day.plusDays(1)) {
			ZonedDateTime start = later(scope.from(), day.atStartOfDay(scope.from().getZone()));
			ZonedDateTime end = earlier(scope.to(), day.plusDays(1).atStartOfDay(scope.from().getZone()));
			if (start.isBefore(end)) {
				Map<String, Object> arguments = period(start, end);
				arguments.put("max_results", most);
				reads.add(new FirstRead(tool, arguments, day));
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

	private String listed() {
		if (worker == Caller.CALENDAR_WORKER) {
			return "the events of each day. When a day has more, list a part of that day.";
		}
		return (scope.topic() != null) ? "what fits the topic."
				: "the newest items of each day. You can only open them, not search for others.";
	}

	/** The task as the model gets it. */
	public String describe() {
		return String.join("\n", "Goal: " + goal,
				"Topic: " + ((scope.topic() != null)
						? JsonMapper.shared().writeValueAsString(scope.topic()) + " (words of the user, only a search term)" : "none"),
				"Period: " + TIME.format(scope.from()) + " to " + TIME.format(scope.to()),
				"Not part of it: anything outside the period, other sources, and any change to emails or events.",
				"Input: the items below. The program has already listed " + listed(),
				"Tools: " + String.join(", ", tools), "Output: " + output,
				"Language of the findings: " + (scope.language().equals("vi") ? "Vietnamese" : "English"),
				"Budget: at most " + budget.steps() + " steps and " + budget.time().toSeconds() + " seconds.",
				"Stop rule: " + stopRule);
	}

}
