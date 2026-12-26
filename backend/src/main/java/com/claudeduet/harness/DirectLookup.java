package com.claudeduet.harness;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Run.Status;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Answers a question that needs one read of one source. The steps are fixed: code picks the tool, the model fills in the
 * search values, one tool call, the model answers, code checks the sources. Nothing that was read can start another call.
 */
@Component
public class DirectLookup {

	static final String ANSWERED = "ANSWERED";

	static final String NOT_FOUND = "NOT_FOUND";

	static final String RETRIEVAL_FAILED = "RETRIEVAL_FAILED";

	static final String INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";

	static final String INVALID_ARGUMENTS = "INVALID_ARGUMENTS";

	private static final String NONE = "none";

	/** The most that the tools return. A smaller number was the wish of the user. */
	private static final int MAX_RESULTS = 20;

	private static final int MAX_ANSWER = 2000;

	private static final DateTimeFormatter NOW = DateTimeFormatter.ofPattern("EEEE yyyy-MM-dd'T'HH:mm:ssxxx '('VV')'",
			Locale.ENGLISH);

	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** How the run ends, and what the user reads. */
	public record Outcome(Status status, String stopReason, String reply) {
	}

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Values(String keywords, String sender, String from, String to, boolean unreadOnly, int maxResults) {
	}

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Answer(String status, String answer, List<String> sourceIds) {

		boolean found() {
			return status.equals("answered");
		}

	}

	/** Arguments that the tool accepts, and the period in words. */
	private record Search(Map<String, Object> arguments, String period) {
	}

	private final CheckedCall<Values> values;

	private final CheckedCall<Answer> answers;

	private final ToolExecutor tools;

	private final ToolDefinitions definitions;

	private final ModelCallRecorder recorder;

	private final Duration longestRead;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	public DirectLookup(ModelClient model, ToolExecutor tools, ToolDefinitions definitions, ModelCallRecorder recorder,
			@Value("${app.mcp.timeout}") Duration longestRead, @Value("${app.time-zone}") String zone) {
		this(model, tools, definitions, recorder, longestRead,
				Clock.system(zone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(zone)));
	}

	DirectLookup(ModelClient model, ToolExecutor tools, ToolDefinitions definitions, ModelCallRecorder recorder,
			Duration longestRead, Clock clock) {
		this.values = call(model, "lookup-arguments", Values.class);
		this.answers = call(model, "lookup-answer", Answer.class);
		this.tools = tools;
		this.definitions = definitions;
		this.recorder = recorder;
		this.longestRead = longestRead;
		this.clock = clock;
	}

	private static <T> CheckedCall<T> call(ModelClient model, String prompt, Class<T> type) {
		PromptTemplate template = PromptTemplate.load(prompt, "v1");
		return new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), type));
	}

	/**
	 * The run must still be open. {@code earlierMessages} is "none", or the conversation that the request belongs to.
	 * @throws ModelException when the model gives no answer or the time of the run is over
	 */
	public Outcome run(UUID runId, SourceType source, String request, String earlierMessages, RunBudget budget) {
		ModelCallListener listener = recorder.forRun(runId);
		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Map<String, String> context = Map.of("now", NOW.format(now.atZone(clock.getZone())), "source",
				source.name().toLowerCase(Locale.ROOT), "earlier_messages", earlierMessages, "request", request);

		Values proposed = values.run(context, answer -> check(source, answer, now), listener, budget).value();
		if (proposed == null) {
			return new Outcome(Status.FAILED, INVALID_ARGUMENTS,
					"I could not turn this into a search. Please name a period, a person or a subject.");
		}
		Search search = search(source, proposed, now);
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read " + source.label());
		}
		ToolResult result = tools.call(runId, tool(source), search.arguments());
		if (result.error()) {
			return new Outcome(Status.FAILED, RETRIEVAL_FAILED,
					result.content().path("message").asString() + ". I did not guess an answer.");
		}
		FoundEntries entries = FoundEntries.of(result.content(), clock.getZone());
		if (entries.size() == 0) {
			return new Outcome(Status.COMPLETED, NOT_FOUND, "I found no "
					+ ((source == SourceType.GMAIL) ? "matching email " : "event ") + search.period() + ".");
		}

		Map<String, String> data = new LinkedHashMap<>(context);
		data.put("period", search.period());
		data.put("entries", entries.forModel());
		Answer answer = answers.run(data, given -> check(given, entries), listener, budget).value();
		if (answer == null) {
			return new Outcome(Status.FAILED, INSUFFICIENT_EVIDENCE, "I read " + count(source, entries) + " "
					+ search.period() + ", but could not give an answer that I can prove from them.");
		}
		String note = (entries.moreAvailable() && proposed.maxResults() == MAX_RESULTS)
				? "\nOnly the first " + entries.size() + " entries were read; there are more." : "";
		return answer.found() ? new Outcome(Status.COMPLETED, ANSWERED, answer.answer().strip() + sources(answer, entries) + note)
				: new Outcome(Status.COMPLETED, NOT_FOUND, notInEntries(source, entries, search) + note);
	}

	private static String tool(SourceType source) {
		return switch (source) {
			case GMAIL -> ToolDefinitions.GMAIL_SEARCH;
			case CALENDAR -> ToolDefinitions.CALENDAR_LIST;
		};
	}

	private List<String> check(SourceType source, Values proposed, Instant now) {
		try {
			search(source, proposed, now);
			return List.of();
		}
		catch (ConnectorException ex) {
			return List.of(ex.getMessage());
		}
	}

	/** Applies the rules of the tool before it is called, because it is called only once. */
	private Search search(SourceType source, Values proposed, Instant now) {
		Map<String, Object> arguments = new LinkedHashMap<>();
		Instant from = time(source, "from", proposed.from());
		Instant to = time(source, "to", proposed.to());
		if (source == SourceType.GMAIL) {
			GmailQuery query = GmailQuery.of(given(proposed.keywords()), given(proposed.sender()), from, to,
					proposed.unreadOnly(), now);
			put(arguments, "keywords", query.keywords());
			put(arguments, "sender", query.sender());
			put(arguments, "unread_only", query.unreadOnly() ? true : null);
			from = query.from();
			to = query.to();
		}
		else {
			CalendarRange range = CalendarRange.of(from, to, now);
			from = range.from();
			to = range.to();
		}
		put(arguments, "from", iso(from));
		put(arguments, "to", (to != null) ? iso(to) : null);
		arguments.put("max_results", proposed.maxResults());
		definitions.find(tool(source)).orElseThrow().check(arguments);
		return new Search(arguments, "from " + minute(from) + " until " + ((to != null) ? minute(to) : "now"));
	}

	private static void put(Map<String, Object> arguments, String name, Object value) {
		if (value != null) {
			arguments.put(name, value);
		}
	}

	private static String given(String value) {
		return (value.isBlank() || value.strip().equalsIgnoreCase(NONE)) ? null : value;
	}

	private static Instant time(SourceType source, String name, String value) {
		if (given(value) == null) {
			return null;
		}
		try {
			return OffsetDateTime.parse(value).toInstant();
		}
		catch (DateTimeException ex) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, source,
					name + " must be a time in ISO 8601 with an offset, or none");
		}
	}

	private String iso(Instant time) {
		return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(time.atZone(clock.getZone()).toOffsetDateTime());
	}

	private String minute(Instant time) {
		return MINUTE.format(time.atZone(clock.getZone()));
	}

	private static List<String> check(Answer answer, FoundEntries entries) {
		List<String> errors = new ArrayList<>();
		if (!answer.found()) {
			if (!answer.sourceIds().isEmpty() || given(answer.answer()) != null) {
				errors.add("status is not_found, so answer must be none and source_ids empty");
			}
			return errors;
		}
		if (answer.answer().isBlank() || given(answer.answer()) == null) {
			errors.add("answer must hold the answer when status is answered");
		}
		if (answer.answer().length() > MAX_ANSWER) {
			errors.add("answer is longer than " + MAX_ANSWER + " characters");
		}
		if (answer.sourceIds().isEmpty()) {
			errors.add("source_ids is empty; name the entries that the answer uses, or use not_found");
		}
		if (!entries.ids().containsAll(answer.sourceIds())) {
			errors.add("source_ids names an entry that was not given");
		}
		return errors;
	}

	private static String sources(Answer answer, FoundEntries entries) {
		return answer.sourceIds()
			.stream()
			.distinct()
			.map(id -> "\n- " + entries.sourceLine(id))
			.collect(Collectors.joining("", "\n\nSources:", ""));
	}

	private static String notInEntries(SourceType source, FoundEntries entries, Search search) {
		return "I read " + count(source, entries) + " " + search.period() + ", and "
				+ ((entries.size() == 1) ? "it does not answer this." : "none of them answers this.")
				+ ((source == SourceType.GMAIL) ? " I only see the beginning of each email." : "");
	}

	private static String count(SourceType source, FoundEntries entries) {
		return entries.size() + ((source == SourceType.GMAIL) ? " email" : " event") + ((entries.size() == 1) ? "" : "s");
	}

}
