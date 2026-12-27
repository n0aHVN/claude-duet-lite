package com.claudeduet.grounding;

import java.util.List;
import java.util.Set;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.harness.Outcome;
import com.claudeduet.persistence.Run.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Each row of the completion check in specs/003-harness-agent/contracts/agent-loop.md. */
class CompletionCheckTests {

	private static final Set<SourceType> NONE = Set.of();

	private static final Set<SourceType> MAIL = Set.of(SourceType.GMAIL);

	private static final Set<SourceType> CALENDAR = Set.of(SourceType.CALENDAR);

	static List<Arguments> rows() {
		return List.of(
				arguments("every read failed", Claim.ANSWERED, new Found(2, NONE, MAIL, 1, false), Status.FAILED,
						Outcome.RETRIEVAL_FAILED),
				arguments("not found, nothing read", Claim.NOT_FOUND, new Found(0, NONE, NONE, 0, false), Status.FAILED,
						Outcome.NO_DECISION),
				arguments("no valid answer", Claim.NONE, new Found(1, MAIL, NONE, 0, false), Status.FAILED,
						Outcome.INSUFFICIENT_EVIDENCE),
				arguments("answered without a proven source", Claim.ANSWERED, new Found(1, MAIL, NONE, 0, false),
						Status.FAILED, Outcome.INSUFFICIENT_EVIDENCE),
				arguments("partial without a proven source", Claim.PARTIAL, new Found(1, MAIL, NONE, 0, false),
						Status.FAILED, Outcome.INSUFFICIENT_EVIDENCE),
				arguments("answered, one source missing", Claim.ANSWERED, new Found(2, MAIL, CALENDAR, 1, false),
						Status.PARTIAL, Outcome.SOURCE_MISSING),
				arguments("partial", Claim.PARTIAL, new Found(1, MAIL, NONE, 1, false), Status.PARTIAL,
						Outcome.SOURCE_MISSING),
				arguments("not found, email cut", Claim.NOT_FOUND, new Found(2, MAIL, NONE, 0, true), Status.PARTIAL,
						Outcome.SOURCE_CUT),
				arguments("not found, one source missing", Claim.NOT_FOUND, new Found(2, MAIL, CALENDAR, 0, false),
						Status.PARTIAL, Outcome.SOURCE_MISSING),
				arguments("not found", Claim.NOT_FOUND, new Found(1, MAIL, NONE, 0, false), Status.COMPLETED,
						Outcome.NOT_FOUND),
				arguments("answered", Claim.ANSWERED, new Found(1, MAIL, NONE, 1, false), Status.COMPLETED,
						Outcome.ANSWERED),
				arguments("answered although an email was cut", Claim.ANSWERED, new Found(2, MAIL, NONE, 1, true),
						Status.COMPLETED, Outcome.ANSWERED),
				arguments("answered from an earlier reply", Claim.ANSWERED, new Found(0, NONE, NONE, 1, false),
						Status.COMPLETED, Outcome.ANSWERED));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("rows")
	void decides(String row, Claim claim, Found found, Status status, String stopReason) {
		assertThat(CompletionCheck.decide(claim, found)).isEqualTo(new Verdict(status, stopReason));
	}

	@ParameterizedTest
	@EnumSource(Claim.class)
	void noClaimCompletesARunWithoutEvidence(Claim claim) {
		assertThat(CompletionCheck.decide(claim, new Found(0, NONE, NONE, 0, false)).status()).isEqualTo(Status.FAILED);
	}

	@Test
	void theClaimCanOnlyLowerTheResult() {
		Found whole = new Found(1, MAIL, NONE, 1, false);
		Found gap = new Found(2, MAIL, CALENDAR, 1, false);

		assertThat(CompletionCheck.decide(Claim.PARTIAL, whole).status()).isEqualTo(Status.PARTIAL);
		assertThat(CompletionCheck.decide(Claim.ANSWERED, gap).status()).isEqualTo(Status.PARTIAL);
	}

}
