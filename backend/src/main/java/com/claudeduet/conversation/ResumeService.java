package com.claudeduet.conversation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.claudeduet.harness.ActiveRuns;
import com.claudeduet.persistence.ProgressFile;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.RunStepRepository;
import com.claudeduet.routing.RunService;
import com.claudeduet.routing.RunService.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Continues interrupted runs, only when the user asks for it, and ends those that are too old. A run was interrupted when
 * it has no end and this process is not handling it.
 */
@Service
public class ResumeService {

	private final RunService runService;

	private final ConversationService conversations;

	private final ActiveRuns active;

	private final RunRepository runs;

	private final RunStepRepository steps;

	private final ProgressFile progress;

	/** Counted from the last finished step. */
	private final Duration continueFor;

	ResumeService(RunService runService, ConversationService conversations, ActiveRuns active, RunRepository runs,
			RunStepRepository steps, ProgressFile progress, @Value("${app.agent.continue-for}") Duration continueFor) {
		this.runService = runService;
		this.conversations = conversations;
		this.active = active;
		this.runs = runs;
		this.steps = steps;
		this.progress = progress;
		this.continueFor = continueFor;
	}

	/**
	 * Returns after the run has ended. A run that had already ended, or is too old, gives its earlier end. Empty when the
	 * user has no such run.
	 * @throws com.claudeduet.routing.RunActiveException when it is being handled right now
	 */
	public Optional<Result> resume(UUID userId, UUID runId) {
		// A run of the email watch is never continued: the next check does its work
		return runs.findByIdAndUserId(runId, userId).filter(run -> run.getRequest() != null).map(run -> {
			if (run.getStatus() != null) {
				return runService.ended(run);
			}
			if (!active.isActive(runId) && isTooOld(run)) {
				return runService.ended(giveUp(run));
			}
			return runService.start(run, conversations.load(run.getConversationId(), run.getStartedAt()).context());
		});
	}

	/** The newest interrupted message, if it can still be continued. */
	public Optional<UUID> continuable(List<Run> oldestFirst) {
		return oldestFirst.reversed()
			.stream()
			.filter(run -> run.getStatus() == null && run.getRequest() != null && !active.isActive(run.getId()))
			.findFirst()
			.filter(run -> !isTooOld(run))
			.map(Run::getId);
	}

	private boolean isTooOld(Run run) {
		return steps.lastOf(run.getId()).orElse(run.getStartedAt()).isBefore(limit());
	}

	private Instant limit() {
		return Instant.now().minus(continueFor);
	}

	private Run giveUp(Run run) {
		run.end(Status.FAILED, Run.INTERRUPTED, Run.INTERRUPTED_REPLY);
		Run ended = runs.save(run);
		steps.deleteProgressOf(run.getId());
		progress.delete(run.getId());
		return ended;
	}

	/** At the start of the app and once an hour. While the app is off nothing can be deleted. */
	@Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
	void endOldOnes() {
		runs.findOpenSince(limit()).stream().filter(run -> !active.isActive(run.getId())).forEach(this::giveUp);
		steps.deleteProgressOfEnded();
		progress.keepOnly(runs.findOpenIds());
	}

}
