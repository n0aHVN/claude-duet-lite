package com.claudeduet.orchestrator;

import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import com.claudeduet.agent.Worker;
import com.claudeduet.agent.WorkerBrief;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.common.UserClock;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.orchestrator.FindingPairs.Pair;
import com.claudeduet.orchestrator.ReviewText.Content;
import com.claudeduet.orchestrator.ReviewText.Source;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.Run;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Coordinates a review with two fixed workers. Code decides who works, on what and how long, checks the findings and writes
 * the report. The model reads the scope from the request and says which findings belong together.
 */
@Component
public class ReviewOrchestrator {

	record Results(WorkerResult emails, WorkerResult events) {
	}

	/** One worker at work. */
	private record Started(WorkerBrief brief, RunBudget share, CompletableFuture<WorkerResult> result) {

		/** Nobody waits for this worker any more when the other one ended the whole run. */
		private void endWith(Started other) {
			other.result.whenComplete((ignored, failure) -> {
				if (failure != null) {
					result.completeExceptionally(failure);
				}
			});
		}

	}

	private final Worker worker;

	private final ScopeReader scopes;

	private final FindingPairs findingPairs;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	private final RunBudgets budgets;

	private final Clock clock;

	ReviewOrchestrator(Worker worker, ScopeReader scopes, FindingPairs findingPairs, ModelCallRecorder recorder,
			AuditTrail audit, RunBudgets budgets, @Value("${app.time-zone}") String zone) {
		this.worker = worker;
		this.scopes = scopes;
		this.findingPairs = findingPairs;
		this.recorder = recorder;
		this.audit = audit;
		this.budgets = budgets;
		this.clock = UserClock.of(zone);
	}

	/** {@code earlier} are the messages that the request may go on with, or "none". */
	public Outcome run(Run run, String earlier, RunBudget budget) {
		budgets.allowReview(budget);
		UUID runId = run.getId();
		ModelCallListener listener = recorder.forRun(runId);
		ZonedDateTime now = budget.now(clock).atZone(clock.getZone()).truncatedTo(ChronoUnit.SECONDS);
		Optional<ReviewScope> read = scopes.read(run.getRequest(), earlier, now, listener, budget);
		if (read.isEmpty()) {
			return new Outcome(Status.FAILED, Outcome.STAGE_FAILED,
					"I could not work out which topic and days to review. Please ask again and name them.");
		}
		ReviewScope scope = read.get();
		Results results = runWorkers(runId, scope.emailBrief(), scope.eventBrief(), budget);
		WorkerResult emails = results.emails();
		WorkerResult events = results.events();
		if (emails.status() == WorkerResult.Status.FAILED && events.status() == WorkerResult.Status.FAILED) {
			return new Outcome(Status.FAILED, Outcome.WORKER_FAILED,
					ReviewText.failure(scope, emails.reason(), events.reason()));
		}
		boolean comparable = !emails.findings().isEmpty() && !events.findings().isEmpty();
		List<Pair> pairs = comparable ? findingPairs.compare(emails, events, listener, budget).orElse(null) : null;
		ReviewText text = new ReviewText(new Content(scope, now, emails, events, pairs));
		text.disagreements().forEach(one -> audit.disagreement(runId, one.about().name(), one.email(), one.event()));
		return outcome(runId, text, emails, events, comparable && pairs == null);
	}

	/** The first reason that fits counts, the worst one first. */
	private static Outcome outcome(UUID runId, ReviewText text, WorkerResult emails, WorkerResult events,
			boolean notCompared) {
		Set<WorkerResult.Status> ends = EnumSet.of(emails.status(), events.status());
		boolean nothing = emails.findings().isEmpty() && events.findings().isEmpty();
		String reason = ends.contains(WorkerResult.Status.FAILED) ? Outcome.WORKER_FAILED
				: ends.contains(WorkerResult.Status.LIMIT_REACHED) ? Outcome.WORKER_LIMIT
						: notCompared ? Outcome.NOT_COMPARED : nothing ? Outcome.NOT_FOUND : Outcome.ANSWERED;
		boolean complete = reason.equals(Outcome.ANSWERED) || reason.equals(Outcome.NOT_FOUND);
		List<Source> sources = text.sources();
		List<Evidence> evidence = IntStream.range(0, sources.size())
			.mapToObj(i -> sources.get(i).items().evidence(runId, i + 1, sources.get(i).label()))
			.toList();
		return new Outcome(complete ? Status.COMPLETED : Status.PARTIAL, reason, text.toString(), evidence,
				passages(runId, sources, emails));
	}

	/** The words that prove the findings about emails. Two findings can begin at the same word; the longer one counts. */
	private static List<EvidencePassage> passages(UUID runId, List<Source> sources, WorkerResult emails) {
		Map<EvidencePassage.Key, EvidencePassage> passages = new LinkedHashMap<>();
		emails.findings().forEach(finding -> finding.places().forEach((label, place) -> {
			int position = sources.indexOf(new Source(emails.items(), label)) + 1;
			EvidencePassage passage = new EvidencePassage(runId, position, place.start(), place.length());
			passages.merge(passage.getKey(), passage, (one, other) -> (one.getLength() >= other.getLength()) ? one : other);
		}));
		return List.copyOf(passages.values());
	}

	/**
	 * Runs both workers at the same time, each with its own share of the budget. A worker that fails or is late is a result
	 * and leaves the other one alone. Only what ends the whole run is thrown, such as an app that is stopping.
	 */
	Results runWorkers(UUID runId, WorkerBrief emails, WorkerBrief events, RunBudget budget) {
		Started first = start(runId, emails, budget);
		Started second = start(runId, events, budget);
		first.endWith(second);
		second.endWith(first);
		try {
			return new Results(await(runId, first), await(runId, second));
		}
		finally {
			first.share().close();
			second.share().close();
		}
	}

	private Started start(UUID runId, WorkerBrief brief, RunBudget budget) {
		RunBudget share = brief.share(budget);
		return new Started(brief, share,
				CompletableFuture.supplyAsync(() -> worker.run(runId, brief, share), Thread::startVirtualThread));
	}

	private WorkerResult await(UUID runId, Started one) {
		Duration left = one.brief().budget().time().minus(one.share().elapsed());
		// The copy ends with null when the time is over. The worker itself may still end in this moment.
		WorkerResult result = join(one.result().copy().completeOnTimeout(null, Math.max(0, left.toMillis()), TimeUnit.MILLISECONDS));
		if (result != null) {
			return result;
		}
		return one.share().close() ? worker.late(runId, one.brief(), one.share()) : join(one.result());
	}

	private static WorkerResult join(CompletableFuture<WorkerResult> result) {
		try {
			return result.join();
		}
		catch (CompletionException ex) {
			if (ex.getCause() instanceof Error error) {
				throw error;
			}
			throw (ex.getCause() instanceof RuntimeException cause) ? cause : ex;
		}
	}

}
