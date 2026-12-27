package com.claudeduet.grounding;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.common.UserClock;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.grounding.EntryAnswerer.Answer;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Run.Status;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Answers from the saved details of emails and events that an earlier reply named, without reading Google. The policy
 * engine selects this only when the details that the request asks for are saved.
 */
@Component
public class ContextAnswer {

	private static final String PERIOD = "saved details of the emails or events that an earlier reply named; not read again, and"
			+ " their text is not here";

	private final EntryAnswerer answerer;

	private final ModelCallRecorder recorder;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	public ContextAnswer(ModelClient model, ModelCallRecorder recorder, @Value("${app.time-zone}") String zone) {
		this(model, recorder, UserClock.of(zone));
	}

	ContextAnswer(ModelClient model, ModelCallRecorder recorder, Clock clock) {
		this.answerer = new EntryAnswerer(model);
		this.recorder = recorder;
		this.clock = clock;
	}

	/** The run must still be open. Empty when the saved details do not answer the request. */
	public Optional<Outcome> run(UUID runId, List<KnownItem> items, String request, String earlierMessages,
			RunBudget budget) {
		FoundEntries entries = FoundEntries.ofKnown(items.stream().map(KnownItem::evidence).toList(), clock.getZone());
		String sources = items.stream()
			.map(item -> item.evidence().getSourceType().name().toLowerCase(Locale.ROOT))
			.distinct()
			.collect(Collectors.joining(" and "));
		Map<String, String> context = Map.of("now",
				UserClock.describe(clock.instant().truncatedTo(ChronoUnit.SECONDS), clock.getZone()), "source", sources,
				"earlier_messages", earlierMessages, "request", request);
		Answer answer = answerer.answer(context, PERIOD, entries, recorder.forRun(runId), budget);
		Verdict verdict = CompletionCheck.decide((answer == null) ? Claim.NONE : answer.claim(),
				new Found(0, Set.of(), Set.of(), (answer == null) ? 0 : answer.proven(entries), false));
		if (verdict.status() != Status.COMPLETED) {
			return Optional.empty();
		}
		return Optional.of(new Outcome(verdict.status(), verdict.stopReason(), answer.withSources(entries),
				answer.evidence(runId, entries)));
	}

}
