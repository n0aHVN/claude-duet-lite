package com.claudeduet.llm;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import com.claudeduet.common.Backoff;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException.Reason;

/**
 * What one run may still use: time, steps of an agent, tokens, cost, branches at the same time and extra tries of model
 * calls. All parts of the run share one budget. Only code sets its limits.
 */
public final class RunBudget {

	/**
	 * @param steps answers of the model inside an agent
	 * @param tokens input and output of all model calls
	 * @param branches things that may run at the same time
	 */
	public record Limits(int steps, int tokens, BigDecimal costUsd, int branches) {

		public static final Limits DEFAULT = new Limits(20, 50_000, new BigDecimal("0.02"), 2);

	}

	/** What a run has used so far. */
	public record Used(int steps, int tokens, BigDecimal costUsd) {
	}

	private final int callRetries;

	private final Backoff backoff;

	private final Clock clock;

	private final Instant deadline;

	private Limits limits;

	private final Semaphore branches;

	private final SavedCalls saved;

	/** Null when the budget belongs to no run. */
	private final Instant runStart;

	/** The budget of the whole run when this is a share of it, otherwise null. */
	private final RunBudget whole;

	private final Instant start;

	private boolean closed;

	private int retriesLeft;

	private int steps;

	private int tokens;

	private BigDecimal cost = BigDecimal.ZERO;

	private BigDecimal mostExpensive = BigDecimal.ZERO;

	RunBudget(int callRetries, int runRetries, Duration firstWait, Duration limit, Clock clock) {
		this(callRetries, runRetries, firstWait, limit, Limits.DEFAULT, clock);
	}

	RunBudget(int callRetries, int runRetries, Duration firstWait, Duration limit, Limits limits, Clock clock) {
		this(callRetries, runRetries, firstWait, limit, limits, clock, SavedCalls.NONE, null);
	}

	RunBudget(int callRetries, int runRetries, Duration firstWait, Duration limit, Limits limits, Clock clock,
			SavedCalls saved, Instant runStart) {
		this(callRetries, runRetries, new Backoff(firstWait), limit, limits, clock, saved, runStart, null);
	}

	private RunBudget(int callRetries, int runRetries, Backoff backoff, Duration limit, Limits limits, Clock clock,
			SavedCalls saved, Instant runStart, RunBudget whole) {
		this.callRetries = callRetries;
		this.retriesLeft = runRetries;
		this.backoff = backoff;
		this.clock = clock;
		this.start = clock.instant();
		this.deadline = start.plus(limit);
		this.limits = limits;
		this.branches = new Semaphore(limits.branches(), true);
		this.saved = saved;
		this.runStart = runStart;
		this.whole = whole;
	}

	/** For code that has selected a path with other limits. What was used so far still counts. */
	synchronized void replaceLimits(Limits limits) {
		this.limits = limits;
	}

	/**
	 * A part of this budget for one worker. What the worker uses counts in both, and both can stop it. It has its own
	 * places for reads at the same time, so that two workers do not wait for each other.
	 * @param longest after this time the share allows nothing more
	 * @param scope keeps the saved steps of the worker apart
	 */
	public RunBudget share(Limits limits, Duration longest, String scope) {
		return new RunBudget(callRetries, 0, backoff, longest, limits, clock, saved.scope(scope), runStart, this);
	}

	/**
	 * Ends a share: it allows nothing more, and nothing of it is saved. Returns whether it was still open, so that only one
	 * of two threads reports how the worker ended.
	 */
	public boolean close() {
		synchronized (this) {
			if (closed) {
				return false;
			}
			closed = true;
		}
		saved.close();
		return true;
	}

	/** Time since this budget began. */
	public Duration elapsed() {
		return Duration.between(start, clock.instant());
	}

	/** How long after the run this share began. */
	public Duration startedAfter() {
		return Duration.between(whole.start, start);
	}

	SavedCalls saved() {
		return saved;
	}

	/**
	 * "Now" for everything that the run computes: its start, so that a run that continues hours later asks for the same
	 * times. Not for the time limit.
	 */
	public Instant now(Clock clock) {
		return (runStart != null) ? runStart : clock.instant();
	}

	/**
	 * Whether something that takes at most {@code longest} can still end in time. In a share it only has to start in time,
	 * because nobody waits for a worker that is late; the time of the whole run counts in full.
	 */
	public synchronized boolean hasTimeFor(Duration longest) {
		if (whole != null) {
			return !closed && clock.instant().isBefore(deadline) && whole.hasTimeFor(longest);
		}
		return !clock.instant().plus(longest).isAfter(deadline);
	}

	/**
	 * The limit that model calls would pass, or empty when they fit. The cost of a call is known only afterwards, so each
	 * one counts as much as the most expensive one so far.
	 * @param calls how many calls
	 * @param size tokens of all these calls together, estimated
	 * @param agent whether they are steps of an agent
	 */
	synchronized Optional<Reason> blocks(int calls, int size, boolean agent) {
		if (closed) {
			return Optional.of(Reason.OUT_OF_TIME);
		}
		if (agent && steps + calls > limits.steps()) {
			return Optional.of(Reason.STEP_LIMIT);
		}
		if (tokens + size > limits.tokens()) {
			return Optional.of(Reason.TOKEN_LIMIT);
		}
		if (cost.add(mostExpensive.multiply(BigDecimal.valueOf(calls))).compareTo(limits.costUsd()) > 0) {
			return Optional.of(Reason.COST_LIMIT);
		}
		return (whole != null) ? whole.blocks(calls, size, agent) : Optional.empty();
	}

	/** Counts a call that was made, also one with an unusable answer. */
	synchronized void charge(Reply reply) {
		tokens += reply.inputTokens() + reply.outputTokens();
		if (reply.costUsd() != null) {
			cost = cost.add(reply.costUsd());
			mostExpensive = mostExpensive.max(reply.costUsd());
		}
		if (whole != null) {
			whole.charge(reply);
		}
	}

	/** Counts one answer of the model inside an agent and returns its number, from 1. */
	synchronized int takeStep() {
		if (whole != null) {
			whole.takeStep();
		}
		return ++steps;
	}

	public synchronized Used used() {
		return new Used(steps, tokens, cost);
	}

	/** Waits until one of the branches is free, then does the work in it. */
	public <T> T inBranch(Supplier<T> work) {
		branches.acquireUninterruptibly();
		try {
			return work.get();
		}
		finally {
			branches.release();
		}
	}

	/**
	 * Uses up one extra try and returns how long to wait before it. Empty when no try is allowed; that costs nothing.
	 * @param retries extra tries that this call already had
	 * @param wanted the wait that the provider asked for, or null
	 */
	synchronized Optional<Duration> takeRetry(int retries, Duration wanted, Duration longestAttempt) {
		if (whole != null) {
			return hasTimeFor(longestAttempt) ? whole.takeRetry(retries, wanted, longestAttempt) : Optional.empty();
		}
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
