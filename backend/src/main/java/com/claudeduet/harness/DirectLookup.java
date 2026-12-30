package com.claudeduet.harness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.grounding.CompletionCheck;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.grounding.EntryAnswerer;
import com.claudeduet.grounding.EntryAnswerer.Answer;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.harness.SearchValues.Search;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Run.Status;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Answers a question that needs one read of one source. The steps are fixed: code picks the tool, the model fills in the
 * search values, one tool call, the model answers, code checks the sources. Nothing that was read can start another call.
 */
@Component
public class DirectLookup {

	/** The most that the tools return. A smaller number was the wish of the user. */
	private static final int MAX_RESULTS = 20;

	private final SearchValues values;

	private final EntryAnswerer answerer;

	private final ToolExecutor tools;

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
		this.values = new SearchValues(model, definitions, clock);
		this.answerer = new EntryAnswerer(model);
		this.tools = tools;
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
		Instant now = budget.now(clock).truncatedTo(ChronoUnit.SECONDS);
		Map<String, String> context = values.context(source, request, earlierMessages, now);

		Search search = values.propose(source, context, now, listener, budget);
		if (search == null) {
			return new Outcome(Status.FAILED, Outcome.INVALID_ARGUMENTS,
					"I could not turn this into a search. Please name a period, a person or a subject.");
		}
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read " + source.label());
		}
		ToolResult result = tools.call(runId, search.tool(), search.arguments());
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
		String note = (entries.moreAvailable() && search.maxResults() == MAX_RESULTS)
				? "\nOnly the first " + entries.size() + " entries were read; there are more." : "";
		return answer.found()
				? new Outcome(verdict.status(), verdict.stopReason(), answer.text() + note, answer.evidence(runId, entries))
				: new Outcome(verdict.status(), verdict.stopReason(), notInEntries(source, entries, search) + note);
	}

	/** One read of one source that succeeded. */
	private static Found read(SourceType source, int proven) {
		return new Found(1, Set.of(source), Set.of(), proven, false);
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
