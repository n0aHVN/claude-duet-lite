package com.claudeduet.harness;

import java.util.List;

import com.claudeduet.approval.Proposal;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.Run.Status;

/**
 * How a path ends a run: what the user reads, and the sources that the reply is based on. The page shows them below the
 * reply, so it does not list them itself. {@code passages} are the proven words in the opened emails among them.
 * {@code draft} is an email, or events, that becomes a card when the run ends, otherwise null.
 */
public record Outcome(Status status, String stopReason, String reply, List<Evidence> evidence,
		List<EvidencePassage> passages, Proposal draft) {

	public static final String ANSWERED = "ANSWERED";

	public static final String NOT_FOUND = "NOT_FOUND";

	public static final String RETRIEVAL_FAILED = "RETRIEVAL_FAILED";

	public static final String INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";

	public static final String INVALID_ARGUMENTS = "INVALID_ARGUMENTS";

	/** The agent needs an answer of the user before it can go on. */
	public static final String HANDED_OVER = "HANDED_OVER";

	/** A source could not be read, or the results hold only a part of the answer. */
	public static final String SOURCE_MISSING = "SOURCE_MISSING";

	/** A review: one worker failed, or both. */
	public static final String WORKER_FAILED = "WORKER_FAILED";

	/** A review: a worker reached a limit, but has findings. */
	public static final String WORKER_LIMIT = "WORKER_LIMIT";

	/** A review: both workers are done, but their findings could not be compared. */
	public static final String NOT_COMPARED = "NOT_COMPARED";

	/** Nothing was found, but only the beginning of a long email was read. */
	public static final String SOURCE_CUT = "SOURCE_CUT";

	/** The model neither asked for a read nor said that it is done. */
	public static final String NO_DECISION = "NO_DECISION";

	/** An action waits for the approval of the user. Nothing was changed. */
	public static final String APPROVAL_REQUIRED = "APPROVAL_REQUIRED";

	/** This email cannot be answered, or not in the way that the user wants. */
	public static final String EMAIL_NOT_POSSIBLE = "EMAIL_NOT_POSSIBLE";

	/** Google has not granted the permission to send. */
	public static final String SENDING_NOT_ALLOWED = "SENDING_NOT_ALLOWED";

	/** Google has not granted the permission to create events. */
	public static final String CREATING_NOT_ALLOWED = "CREATING_NOT_ALLOWED";

	/** The email announces no meeting that can be put in the calendar. */
	public static final String NO_EVENT = "NO_EVENT";

	/** The user agreed in the chat. Only the button on the card sends. */
	public static final String USE_CARD = "USE_CARD";

	/** A step of a workflow gave no result that passed its checks. */
	public static final String STAGE_FAILED = "STAGE_FAILED";

	public static final String NO_PROGRESS = "NO_PROGRESS";

	public static final String OUT_OF_TIME = "OUT_OF_TIME";

	public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

	/** A saved step does not fit the updated app. */
	public static final String CANNOT_CONTINUE = "CANNOT_CONTINUE";

	public Outcome {
		evidence = List.copyOf(evidence);
		passages = List.copyOf(passages);
	}

	public Outcome(Status status, String stopReason, String reply, List<Evidence> evidence,
			List<EvidencePassage> passages) {
		this(status, stopReason, reply, evidence, passages, null);
	}

	/** For sources of which only details or previews were used. */
	public Outcome(Status status, String stopReason, String reply, List<Evidence> evidence) {
		this(status, stopReason, reply, evidence, List.of());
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
