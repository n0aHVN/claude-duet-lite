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

	private final Limits limits;

	private final Semaphore branches;

	private final SavedCalls saved;

	/** Null when the budget belongs to no run. */
	private final Instant runStart;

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
		this.callRetries = callRetries;
		this.retriesLeft = runRetries;
		this.backoff = new Backoff(firstWait);
		this.clock = clock;
		this.deadline = clock.instant().plus(limit);
		this.limits = limits;
		this.branches = new Semaphore(limits.branches(), true);
		this.saved = saved;
		this.runStart = runStart;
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

	/** Whether something that takes at most {@code longest} can still end in time. */
	public boolean hasTimeFor(Duration longest) {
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
		if (agent && steps + calls > limits.steps()) {
			return Optional.of(Reason.STEP_LIMIT);
		}
		if (tokens + size > limits.tokens()) {
			return Optional.of(Reason.TOKEN_LIMIT);
		}
		if (cost.add(mostExpensive.multiply(BigDecimal.valueOf(calls))).compareTo(limits.costUsd()) > 0) {
			return Optional.of(Reason.COST_LIMIT);
		}
		return Optional.empty();
	}

	/** Counts a call that was made, also one with an unusable answer. */
	synchronized void charge(Reply reply) {
		tokens += reply.inputTokens() + reply.outputTokens();
		if (reply.costUsd() != null) {
			cost = cost.add(reply.costUsd());
			mostExpensive = mostExpensive.max(reply.costUsd());
		}
	}

	/** Counts one answer of the model inside an agent and returns its number, from 1. */
	synchronized int takeStep() {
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
