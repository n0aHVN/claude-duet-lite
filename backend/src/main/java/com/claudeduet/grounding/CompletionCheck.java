package com.claudeduet.grounding;

import java.util.Set;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.harness.Outcome;
import com.claudeduet.persistence.Run.Status;

/**
 * Decides what a finished path is worth. The model only claims something; code compares it with what was really read, so a
 * run never ends as completed without evidence. Limits and questions to the user do not come here.
 */
public final class CompletionCheck {

	/** What the model says about its answer. */
	public enum Claim {

		ANSWERED, PARTIAL, NOT_FOUND,
		/** It gave no answer that passed the checks. */
		NONE

	}

	/**
	 * What code knows.
	 * @param reads how often something was read or tried in this run
	 * @param readable sources that answered at least once
	 * @param missing sources that were tried and never answered
	 * @param proven how many sources of the answer were really read, now or by an earlier reply
	 * @param cut whether an opened email goes on after the part that was read
	 */
	public record Found(int reads, Set<SourceType> readable, Set<SourceType> missing, int proven, boolean cut) {
	}

	public record Verdict(Status status, String stopReason) {
	}

	private CompletionCheck() {
	}

	/** The first rule that fits counts. The claim can only lower the result. */
	public static Verdict decide(Claim claim, Found found) {
		if (found.reads() > 0 && found.readable().isEmpty()) {
			return new Verdict(Status.FAILED, Outcome.RETRIEVAL_FAILED);
		}
		boolean answers = claim == Claim.ANSWERED || claim == Claim.PARTIAL;
		if (claim == Claim.NOT_FOUND && found.reads() == 0) {
			return new Verdict(Status.FAILED, Outcome.NO_DECISION);
		}
		if (claim == Claim.NONE || (answers && found.proven() == 0)) {
			return new Verdict(Status.FAILED, Outcome.INSUFFICIENT_EVIDENCE);
		}
		if (claim == Claim.NOT_FOUND && found.cut()) {
			return new Verdict(Status.PARTIAL, Outcome.SOURCE_CUT);
		}
		if (claim == Claim.PARTIAL || !found.missing().isEmpty()) {
			return new Verdict(Status.PARTIAL, Outcome.SOURCE_MISSING);
		}
		return new Verdict(Status.COMPLETED, answers ? Outcome.ANSWERED : Outcome.NOT_FOUND);
	}

}
