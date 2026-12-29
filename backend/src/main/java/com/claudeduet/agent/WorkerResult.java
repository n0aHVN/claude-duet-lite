package com.claudeduet.agent;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.FindingCheck.Refusal;
import com.claudeduet.grounding.ReadItems;

/**
 * What one worker found, what is missing and what it used.
 *
 * @param reason null when it is completed
 * @param items what the worker read; the sources of the findings are labels in it
 */
public record WorkerResult(Status status, Reason reason, List<Checked> findings, List<Gap> gaps, Counts counts,
		ReadItems items) {

	public enum Status {

		/** Also when nothing was found. */
		COMPLETED,
		/** It has findings, but had to stop early. */
		LIMIT_REACHED, FAILED

	}

	public enum Reason {

		OUT_OF_TIME, STEP_LIMIT, TOKEN_LIMIT, COST_LIMIT, RETRIEVAL_FAILED, MODEL_FAILED, INVALID_OUTPUT,
		/** Every finding was refused. */
		NO_EVIDENCE

	}

	/** Something that was not read. The report puts it into words in the language of the user. */
	public record Gap(Kind kind, LocalDate day) {

		public enum Kind {

			/** The day has more items than were read. */
			MORE_THAT_DAY,
			/** The search for the topic has more results than were read. No day. */
			MORE_ABOUT_TOPIC, DAY_NOT_READ,
			/** The worker wanted to open more emails than it may. No day. */
			MORE_TO_OPEN,
			/** It had more findings than it may return. No day. */
			MORE_FINDINGS,
			/** Without a topic: events that were read, but have no finding. No day. */
			EVENTS_LEFT_OUT

		}

	}

	/** Counted by code. {@code steps}, {@code tokens} and {@code costUsd} are what its share of the budget was charged. */
	public record Counts(int read, int opened, int accepted, Map<Refusal, Integer> refused, int steps, int tokens,
			BigDecimal costUsd) {
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "WorkerResult[" + status + ", " + reason + ", " + findings.size() + " findings]";
	}

}
