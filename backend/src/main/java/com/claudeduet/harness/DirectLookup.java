package com.claudeduet.harness;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.connectors.gmail.GmailQuery.Mailbox;
import com.claudeduet.grounding.CompletionCheck;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.grounding.EntryAnswerer;
import com.claudeduet.grounding.EntryAnswerer.Answer;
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

	private static final String NONE = "none";

	/** The most that the tools return. A smaller number was the wish of the user. */
	private static final int MAX_RESULTS = 20;

	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Values(String keywords, String sender, String mailbox, String from, String to, boolean unreadOnly,
			int maxResults) {
	}

	/** Arguments that the tool accepts, and the period in words. */
	private record Search(Map<String, Object> arguments, String period) {
	}

	private final CheckedCall<Values> values;

	private final EntryAnswerer answerer;

	private final ToolExecutor tools;

	private final ToolDefinitions definitions;

	private final ModelCallRecorder recorder;

	private final Duration longestRead;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	public DirectLookup(ModelClient model, ToolExecutor tools, ToolDefinitions definitions, ModelCallRecorder recorder,
			@Value("${app.mcp.timeout}") Duration longestRead, @Value("${app.time-zone}") String zone) {
		this(model, tools, definitions, recorder, longestRead, UserClock.of(zone));
	}

	DirectLookup(ModelClient model, ToolExecutor tools, ToolDefinitions definitions, ModelCallRecorder recorder,
			Duration longestRead, Clock clock) {
		PromptTemplate template = PromptTemplate.load("lookup-arguments", "v2");
		this.values = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Values.class));
		this.answerer = new EntryAnswerer(model);
		this.tools = tools;
		this.definitions = definitions;
		this.recorder = recorder;
		this.longestRead = longestRead;
		this.clock = clock;
	}

	/**
	 * The run must still be open. {@code earlierMessages} is "none", or the conversation that the request belongs to.
	 * @throws ModelException when the model gives no answer or the time of the run is over
	 */
	public Outcome run(UUID runId, SourceType source, String request, String earlierMessages, RunBudget budget) {
		ModelCallListener listener = recorder.forRun(runId);
		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Map<String, String> context = Map.of("now", UserClock.describe(now, clock.getZone()), "source",
				source.name().toLowerCase(Locale.ROOT), "earlier_messages", earlierMessages, "request", request);

		Values proposed = values.run(context, answer -> check(source, answer, now), listener, budget).value();
		if (proposed == null) {
			return new Outcome(Status.FAILED, Outcome.INVALID_ARGUMENTS,
					"I could not turn this into a search. Please name a period, a person or a subject.");
		}
		Search search = search(source, proposed, now);
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read " + source.label());
		}
		ToolResult result = tools.call(runId, tool(source), search.arguments());
		if (result.error()) {
			return new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED,
					result.content().path("message").asString() + ". I did not guess an answer.");
		}
		FoundEntries entries = FoundEntries.of(result.content(), clock.getZone());
		if (entries.size() == 0) {
			Verdict nothing = CompletionCheck.decide(Claim.NOT_FOUND, read(source, 0));
			return new Outcome(nothing.status(), nothing.stopReason(), "I found no "
					+ ((source == SourceType.GMAIL) ? "matching email " : "event ") + search.period() + ".");
		}

		Answer answer = answerer.answer(context, search.period(), entries, listener, budget);
		Verdict verdict = CompletionCheck.decide((answer == null) ? Claim.NONE : answer.claim(),
				read(source, (answer == null) ? 0 : answer.proven(entries)));
		if (verdict.status() == Status.FAILED) {
			return new Outcome(verdict.status(), verdict.stopReason(), "I read " + count(source, entries) + " "
					+ search.period() + ", but could not give an answer that I can prove from them.");
		}
		String note = (entries.moreAvailable() && proposed.maxResults() == MAX_RESULTS)
				? "\nOnly the first " + entries.size() + " entries were read; there are more." : "";
		return answer.found()
				? new Outcome(verdict.status(), verdict.stopReason(), answer.withSources(entries) + note, answer.evidence(runId, entries))
				: new Outcome(verdict.status(), verdict.stopReason(), notInEntries(source, entries, search) + note);
	}

	/** One read of one source that succeeded. */
	private static Found read(SourceType source, int proven) {
		return new Found(1, Set.of(source), Set.of(), proven, false);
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
			GmailQuery query = GmailQuery.of(given(proposed.keywords()), given(proposed.sender()),
					Mailbox.of(proposed.mailbox()), from, to, proposed.unreadOnly(), now);
			put(arguments, "keywords", query.keywords());
			put(arguments, "sender", query.sender());
			arguments.put("mailbox", query.mailbox().id());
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

	private static String notInEntries(SourceType source, FoundEntries entries, Search search) {
		return "I read " + count(source, entries) + " " + search.period() + ", and "
				+ ((entries.size() == 1) ? "it does not answer this." : "none of them answers this.")
				+ ((source == SourceType.GMAIL) ? " I only see the beginning of each email." : "");
	}

	private static String count(SourceType source, FoundEntries entries) {
		return entries.size() + ((source == SourceType.GMAIL) ? " email" : " event") + ((entries.size() == 1) ? "" : "s");
	}

}
