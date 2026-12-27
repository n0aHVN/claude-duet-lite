package com.claudeduet.harness;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Plans the reads of an agent. The model proposes typed steps, code decides when each one is done or has failed. A plan
 * holds no text and no action that changes something, and it does not bind the agent.
 */
@Component
public class Planner {

	private static final int MAX_STEPS = 5;

	enum Action {

		SEARCH_EMAIL(ToolDefinitions.GMAIL_SEARCH), OPEN_EMAIL(ToolDefinitions.GMAIL_GET),
		LIST_EVENTS(ToolDefinitions.CALENDAR_LIST);

		private final String tool;

		Action(String tool) {
			this.tool = tool;
		}

	}

	enum DoneWhen {

		READ_SUCCEEDED, ITEM_FOUND, EMAIL_OPENED;

		private boolean isMet(ReadEnd read) {
			return read.succeeded() && (this != ITEM_FOUND || read.found() > 0);
		}

	}

	enum Status {

		OPEN, DONE, FAILED

	}

	record PlanStep(int id, Action action, DoneWhen doneWhen, Status status) {

		private PlanStep with(Status other) {
			return new PlanStep(id, action, doneWhen, other);
		}

		private String line() {
			return id + ". " + action + ", done when " + doneWhen + ": " + status;
		}

	}

	/** How one read ended. {@code found} is the number of its items. */
	record ReadEnd(String tool, boolean succeeded, int found) {
	}

	/** What the model wrote. */
	record Proposal(List<Wanted> steps) {

		@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
		record Wanted(Action action, DoneWhen doneWhen) {
		}

	}

	/** The plan of one run, with the steps of the plans before it that are not open any more. */
	static final class Plan {

		private final List<PlanStep> steps = new ArrayList<>();

		private int plans;

		private boolean failed;

		private void take(List<Proposal.Wanted> wanted) {
			steps.removeIf(step -> step.status() == Status.OPEN);
			wanted.forEach(one -> steps.add(new PlanStep(steps.size() + 1, one.action(), one.doneWhen(), Status.OPEN)));
			plans++;
			failed = false;
		}

		/** Takes over the reads of one step of the agent. A kind of read fails only when none of them met its condition. */
		void after(List<ReadEnd> reads) {
			for (Action action : Action.values()) {
				List<ReadEnd> left = new ArrayList<>(reads.stream().filter(read -> read.tool().equals(action.tool)).toList());
				boolean met = left.isEmpty();
				for (int i = 0; i < steps.size(); i++) {
					PlanStep step = steps.get(i);
					if (step.action() != action || step.status() != Status.OPEN) {
						continue;
					}
					Optional<ReadEnd> fitting = left.stream().filter(step.doneWhen()::isMet).findFirst();
					if (fitting.isPresent()) {
						left.remove(fitting.get());
						steps.set(i, step.with(Status.DONE));
						met = true;
					}
					else if (!met) {
						steps.set(i, step.with(Status.FAILED));
						failed = true;
						break;
					}
				}
			}
		}

		/** Whether a step has failed since the last plan. */
		boolean hasFailed() {
			return failed;
		}

		int plans() {
			return plans;
		}

		List<PlanStep> steps() {
			return List.copyOf(steps);
		}

		String describe() {
			return steps.stream().map(PlanStep::line).collect(Collectors.joining("\n"));
		}

	}

	private final CheckedCall<Proposal> call;

	private final int maxNewPlans;

	public Planner(ModelClient model, @Value("${app.agent.max-new-plans}") int maxNewPlans) {
		PromptTemplate prompt = PromptTemplate.load("agent-plan", "v1");
		this.call = new CheckedCall<>(model, prompt, new OutputValidator<>(prompt.schema(), Proposal.class));
		this.maxNewPlans = maxNewPlans;
	}

	/**
	 * @param meant the lines of the items that the request is about, or {@code none}
	 * @throws com.claudeduet.llm.ModelException when the model fails or a limit of the run is reached
	 */
	Plan first(String request, String procedure, String meant, boolean emailIsMeant, ModelCallListener listener,
			RunBudget budget) {
		Plan plan = new Plan();
		plan.take(propose(request, procedure, meant, "none", listener, budget)
			.orElseGet(() -> List.of(emailIsMeant ? new Proposal.Wanted(Action.OPEN_EMAIL, DoneWhen.EMAIL_OPENED)
					: new Proposal.Wanted(Action.SEARCH_EMAIL, DoneWhen.ITEM_FOUND))));
		return plan;
	}

	/** Plans again after a failed step. False when the run may not, or when the model gave no usable plan. */
	boolean again(Plan plan, String request, String procedure, String meant, ModelCallListener listener, RunBudget budget) {
		if (!plan.hasFailed() || plan.plans() > maxNewPlans) {
			return false;
		}
		Optional<List<Proposal.Wanted>> steps = propose(request, procedure, meant, plan.describe(), listener, budget);
		steps.ifPresentOrElse(plan::take, () -> plan.take(List.of()));
		return steps.isPresent();
	}

	private Optional<List<Proposal.Wanted>> propose(String request, String procedure, String meant, String earlier,
			ModelCallListener listener, RunBudget budget) {
		return Optional.ofNullable(call.run(Map.of("procedure", procedure, "meant_items", meant, "earlier_steps", earlier,
				"request", request), Planner::check, listener, budget).value()).map(Proposal::steps);
	}

	private static List<String> check(Proposal proposal) {
		List<String> errors = new ArrayList<>();
		if (proposal.steps().isEmpty() || proposal.steps().size() > MAX_STEPS) {
			errors.add("steps must hold 1 to " + MAX_STEPS + " steps");
		}
		if (proposal.steps()
			.stream()
			.anyMatch(step -> (step.action() == Action.OPEN_EMAIL) != (step.doneWhen() == DoneWhen.EMAIL_OPENED))) {
			errors.add("done_when must be EMAIL_OPENED for OPEN_EMAIL, and READ_SUCCEEDED or ITEM_FOUND for the others");
		}
		return errors;
	}

}
