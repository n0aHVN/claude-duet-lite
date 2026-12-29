package com.claudeduet.llm;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import com.claudeduet.llm.RunBudget.Limits;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Creates the budget of a run from the settings. */
@Component
public class RunBudgets {

	/** Two shares of 60,000 and 20,000 tokens, and the rest for the scope and the comparison. */
	private static final int REVIEW_TOKENS = 90_000;

	/** 60 seconds for the workers and enough for the calls before and after them. */
	private static final Duration REVIEW_TIME = Duration.ofSeconds(125);

	private final int callRetries;

	private final int runRetries;

	private final Duration retryDelay;

	private final Duration limit;

	private final Limits limits;

	private final Limits reviewLimits;

	@Autowired
	public RunBudgets(@Value("${app.llm.call-retries}") int callRetries,
			@Value("${app.llm.run-retries}") int runRetries, @Value("${app.llm.retry-delay}") Duration retryDelay,
			@Value("${app.llm.run-limit}") Duration limit, @Value("${app.agent.max-steps}") int steps,
			@Value("${app.run.max-tokens}") int tokens, @Value("${app.run.max-cost}") BigDecimal costUsd,
			@Value("${app.agent.max-parallel-reads}") int branches, @Value("${app.review.max-tokens}") int reviewTokens) {
		this(callRetries, runRetries, retryDelay, limit, new Limits(steps, tokens, costUsd, branches),
				new Limits(steps, reviewTokens, costUsd, branches));
	}

	public RunBudgets(int callRetries, int runRetries, Duration retryDelay, Duration limit, Limits limits) {
		this(callRetries, runRetries, retryDelay, limit, limits, limits);
	}

	private RunBudgets(int callRetries, int runRetries, Duration retryDelay, Duration limit, Limits limits,
			Limits reviewLimits) {
		this.callRetries = callRetries;
		this.runRetries = runRetries;
		this.retryDelay = retryDelay;
		this.limit = limit;
		this.limits = limits;
		this.reviewLimits = reviewLimits;
	}

	/** The time of the run starts now, so call this once, at its beginning. */
	public RunBudget start() {
		return new RunBudget(callRetries, runRetries, retryDelay, limit, limits, Clock.systemUTC());
	}

	/** For a run that can be continued. {@code runStart} is when it began for the first time. */
	public RunBudget start(SavedCalls saved, Instant runStart) {
		return new RunBudget(callRetries, runRetries, retryDelay, limit, limits, Clock.systemUTC(), saved, runStart);
	}

	/** Whether a review can still be done with what a run would have left under the limits of a review. */
	public boolean hasRoomForReview(RunBudget budget) {
		return reviewLimits.tokens() - budget.used().tokens() >= REVIEW_TOKENS && budget.hasTimeFor(REVIEW_TIME);
	}

	/** Gives a run the limits of a review with two workers. Only code that has selected a review may call it. */
	public void allowReview(RunBudget budget) {
		budget.replaceLimits(reviewLimits);
	}

	/** For model calls that belong to no run, such as the evaluation. */
	public static RunBudget defaults() {
		return new RunBudgets(3, 4, Duration.ofSeconds(1), Duration.ofSeconds(140), Limits.DEFAULT).start();
	}

}
