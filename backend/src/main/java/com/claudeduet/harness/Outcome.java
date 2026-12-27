package com.claudeduet.harness;

import java.util.List;

import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run.Status;

/** How a path ends a run: what the user reads, and the sources that the reply names. */
public record Outcome(Status status, String stopReason, String reply, List<Evidence> evidence) {

	public static final String ANSWERED = "ANSWERED";

	public static final String NOT_FOUND = "NOT_FOUND";

	public static final String RETRIEVAL_FAILED = "RETRIEVAL_FAILED";

	public static final String INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";

	public static final String INVALID_ARGUMENTS = "INVALID_ARGUMENTS";

	/** The agent needs an answer of the user before it can go on. */
	public static final String HANDED_OVER = "HANDED_OVER";

	/** A source could not be read, or the results hold only a part of the answer. */
	public static final String SOURCE_MISSING = "SOURCE_MISSING";

	/** Nothing was found, but only the beginning of a long email was read. */
	public static final String SOURCE_CUT = "SOURCE_CUT";

	/** The model neither asked for a read nor said that it is done. */
	public static final String NO_DECISION = "NO_DECISION";

	/** An action waits for the approval of the user. Nothing was changed. */
	public static final String APPROVAL_REQUIRED = "APPROVAL_REQUIRED";

	public static final String NO_PROGRESS = "NO_PROGRESS";

	public static final String OUT_OF_TIME = "OUT_OF_TIME";

	public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

	public Outcome {
		evidence = List.copyOf(evidence);
	}

	/** For a reply that names no source. */
	public Outcome(Status status, String stopReason, String reply) {
		this(status, stopReason, reply, List.of());
	}

	/** Without the reply, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "Outcome[" + status + ", " + stopReason + "]";
	}

}
