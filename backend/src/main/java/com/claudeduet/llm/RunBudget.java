package com.claudeduet.llm;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import com.claudeduet.common.Backoff;

/** What one run may still use: extra tries of model calls, and time. All steps of the run share one budget. */
public final class RunBudget {

	private final int callRetries;

	private final Backoff backoff;

	private final Clock clock;

	private final Instant deadline;

	private int retriesLeft;

	RunBudget(int callRetries, int runRetries, Duration firstWait, Duration limit, Clock clock) {
		this.callRetries = callRetries;
		this.retriesLeft = runRetries;
		this.backoff = new Backoff(firstWait);
		this.clock = clock;
		this.deadline = clock.instant().plus(limit);
	}

	/** Whether something that takes at most {@code longest} can still end in time. */
	public boolean hasTimeFor(Duration longest) {
		return !clock.instant().plus(longest).isAfter(deadline);
	}

	/**
	 * Uses up one extra try and returns how long to wait before it. Empty when no try is allowed; that costs nothing.
	 * @param retries extra tries that this call already had
	 * @param wanted the wait that the provider asked for, or null
	 */
	synchronized Optional<Duration> takeRetry(int retries, Duration wanted, Duration longestAttempt) {
		if (retries >= callRetries || retriesLeft == 0) {
			return Optional.empty();
		}
		Duration wait = backoff.delay(retries);
		if (wanted != null && wanted.compareTo(wait) > 0) {
			wait = wanted;
		}
		if (!hasTimeFor(wait.plus(longestAttempt))) {
			return Optional.empty();
		}
		retriesLeft--;
		return Optional.of(wait);
	}

}
