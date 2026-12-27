package com.claudeduet.harness;

import java.util.List;
import java.util.stream.Stream;

import com.claudeduet.harness.Planner.Plan;
import com.claudeduet.harness.Planner.PlanStep;
import com.claudeduet.harness.Planner.ReadEnd;
import com.claudeduet.harness.Planner.Status;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.ToolDefinitions;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The model proposes the steps, code decides when one is done. */
class PlannerTests {

	private static final ReadEnd FOUND = new ReadEnd(ToolDefinitions.GMAIL_SEARCH, true, 2);

	private static final ReadEnd NOTHING = new ReadEnd(ToolDefinitions.GMAIL_SEARCH, true, 0);

	private static final ReadEnd OPENED = new ReadEnd(ToolDefinitions.GMAIL_GET, true, 1);

	private static final ReadEnd NOT_OPENED = new ReadEnd(ToolDefinitions.GMAIL_GET, false, 0);

	private final ModelClient model = mock(ModelClient.class);

	private final Planner planner = new Planner(model, 2);

	/** Each step is written as {@code action done_when}. */
	private void proposes(String... steps) {
		String json = "{\"steps\":[" + String.join(",", Stream.of(steps)
			.map(step -> step.split(" "))
			.map(step -> "{\"action\":\"" + step[0] + "\",\"done_when\":\"" + step[1] + "\"}")
			.toList()) + "]}";
		when(model.complete(any(ModelClient.Request.class))).thenReturn(new ModelClient.Reply(json, "test", 10, 10, null));
	}

	private Plan first(boolean emailIsMeant) {
		return planner.first("Hi", "none", "none", emailIsMeant, ModelCallListener.NONE, RunBudgets.defaults());
	}

	private boolean again(Plan plan) {
		return planner.again(plan, "Hi", "none", "none", ModelCallListener.NONE, RunBudgets.defaults());
	}

	private static List<Status> states(Plan plan) {
		return plan.steps().stream().map(PlanStep::status).toList();
	}

	@Test
	void codeDecidesWhenAStepIsDone() {
		proposes("SEARCH_EMAIL ITEM_FOUND", "OPEN_EMAIL EMAIL_OPENED", "OPEN_EMAIL EMAIL_OPENED");
		Plan plan = first(false);
		assertThat(states(plan)).containsOnly(Status.OPEN);

		plan.after(List.of(NOTHING, FOUND));
		assertThat(states(plan)).as("one of two searches is enough").containsExactly(Status.DONE, Status.OPEN, Status.OPEN);

		plan.after(List.of(OPENED, NOT_OPENED));
		assertThat(states(plan)).containsExactly(Status.DONE, Status.DONE, Status.OPEN);
		assertThat(plan.hasFailed()).isFalse();

		plan.after(List.of(NOT_OPENED));
		assertThat(states(plan)).containsExactly(Status.DONE, Status.DONE, Status.FAILED);
		assertThat(plan.hasFailed()).isTrue();
	}

	@Test
	void findingNothingCanBeAnAnswerToo() {
		proposes("SEARCH_EMAIL READ_SUCCEEDED");
		Plan plan = first(false);

		plan.after(List.of(NOTHING));

		assertThat(states(plan)).containsExactly(Status.DONE);
	}

	@Test
	void plansAgainAtMostTwice() {
		proposes("SEARCH_EMAIL ITEM_FOUND");
		Plan plan = first(false);
		assertThat(again(plan)).as("nothing has failed").isFalse();
		for (int i = 0; i < 2; i++) {
			plan.after(List.of(NOTHING));
			assertThat(again(plan)).isTrue();
		}
		plan.after(List.of(NOTHING));

		assertThat(again(plan)).isFalse();
		assertThat(states(plan)).containsExactly(Status.FAILED, Status.FAILED, Status.FAILED);
		verify(model, times(3)).complete(any(ModelClient.Request.class));
	}

	@Test
	void aPlanWithAnUnknownActionIsReplacedByAReadThatCodeChooses() {
		proposes("SEND_EMAIL READ_SUCCEEDED");
		assertThat(first(true).steps()).extracting(PlanStep::action).containsExactly(Planner.Action.OPEN_EMAIL);

		proposes("OPEN_EMAIL ITEM_FOUND");
		assertThat(first(false).steps()).extracting(PlanStep::action).containsExactly(Planner.Action.SEARCH_EMAIL);
	}

}
