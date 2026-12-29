package com.claudeduet.orchestrator;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import com.claudeduet.agent.Worker;
import com.claudeduet.agent.WorkerBrief;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.llm.RunBudget;
import org.springframework.stereotype.Component;

/**
 * Coordinates a review with two fixed workers. Code decides who works, on what and how long. The scope of a review and its
 * report follow with CDL-23.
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

	ReviewOrchestrator(Worker worker) {
		this.worker = worker;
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
