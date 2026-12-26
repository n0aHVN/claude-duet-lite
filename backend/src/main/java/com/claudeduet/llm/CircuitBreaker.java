package com.claudeduet.llm;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Leaves a model alone for a while when it keeps failing. After the pause one trial call decides. When
 * {@link #allowsCall()} returned true, {@link #worked()} or {@link #failed()} must follow, or a trial never ends.
 */
class CircuitBreaker {

	private final int pauseAfter;

	private final Duration pause;

	private final Clock clock;

	private int failuresInARow;

	/** Null while the model is used normally. */
	private Instant pausedUntil;

	private boolean trialRunning;

	/** {@code pauseAfter} 0 means that there is never a pause. */
	CircuitBreaker(int pauseAfter, Duration pause, Clock clock) {
		this.pauseAfter = pauseAfter;
		this.pause = pause;
		this.clock = clock;
	}

	synchronized boolean allowsCall() {
		if (pausedUntil == null) {
			return true;
		}
		if (trialRunning || clock.instant().isBefore(pausedUntil)) {
			return false;
		}
		trialRunning = true;
		return true;
	}

	synchronized void worked() {
		failuresInARow = 0;
		pausedUntil = null;
		trialRunning = false;
	}

	/** Only for temporary failures. A call that started before the pause does not make it longer. */
	synchronized void failed() {
		if (pauseAfter == 0) {
			return;
		}
		failuresInARow++;
		if (trialRunning || (pausedUntil == null && failuresInARow >= pauseAfter)) {
			pausedUntil = clock.instant().plus(pause);
			trialRunning = false;
		}
	}

}
