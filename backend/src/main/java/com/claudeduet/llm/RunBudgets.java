package com.claudeduet.llm;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Creates the budget of a run from the settings. */
@Component
public class RunBudgets {

	private final int callRetries;

	private final int runRetries;

	private final Duration retryDelay;

	private final Duration limit;

	public RunBudgets(@Value("${app.llm.call-retries}") int callRetries,
			@Value("${app.llm.run-retries}") int runRetries, @Value("${app.llm.retry-delay}") Duration retryDelay,
			@Value("${app.llm.run-limit}") Duration limit) {
		this.callRetries = callRetries;
		this.runRetries = runRetries;
		this.retryDelay = retryDelay;
		this.limit = limit;
	}

	/** The time of the run starts now, so call this once, at its beginning. */
	public RunBudget start() {
		return new RunBudget(callRetries, runRetries, retryDelay, limit, Clock.systemUTC());
	}

	/** For model calls that belong to no run, such as the evaluation. */
	public static RunBudget defaults() {
		return new RunBudgets(3, 4, Duration.ofSeconds(1), Duration.ofSeconds(140)).start();
	}

}
