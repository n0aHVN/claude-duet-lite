package com.claudeduet.routing;

import java.util.List;
import java.util.Set;

import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.PolicyEngine.Route;
import com.claudeduet.routing.RequestAnalysis.Intent;
import com.claudeduet.routing.RequestAnalysis.Subtask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.claudeduet.routing.RequestAnalysis.NONE;
import static org.assertj.core.api.Assertions.assertThat;

/** Labelled descriptions and the path each of them must get. */
class PolicyEngineTests {

	private static final Resources ALL_WORKERS = new Resources(Set.of(Capability.GMAIL, Capability.CALENDAR), true);

	private static final Subtask READ_MAIL = new Subtask("read mail", "gmail", true);

	private static final Subtask READ_EVENTS = new Subtask("read events", "calendar", true);

	private final PolicyEngine policy = new PolicyEngine(new WorkflowRegistry());

	/** A description that every test changes in one or two places. */
	private static final class Description {

		private Intent intent = Intent.LOOKUP;

		private List<String> capabilities = List.of("gmail", "calendar");

		private List<Subtask> subtasks = List.of();

		private String workflow = NONE;

		private boolean dynamic;

		private int separateRequests = 1;

		private String question = NONE;

		private RoutePattern recommended = RoutePattern.SINGLE_AGENT;

		private double confidence = 0.9;

		private RequestAnalysis build() {
			return new RequestAnalysis(intent, capabilities, subtasks, workflow, dynamic, separateRequests, question,
					recommended, confidence);
		}

	}

	private static Description dailyBrief() {
		Description brief = new Description();
		brief.intent = Intent.DAILY_BRIEF;
		brief.workflow = "daily-brief";
		brief.recommended = RoutePattern.WORKFLOW;
		return brief;
	}

	private static Description review() {
		Description review = new Description();
		review.intent = Intent.MULTI_SOURCE_REVIEW;
		review.subtasks = List.of(READ_MAIL, READ_EVENTS);
		review.recommended = RoutePattern.MULTI_AGENT;
		return review;
	}

	private static Description lookup() {
		Description lookup = new Description();
		lookup.capabilities = List.of("calendar");
		lookup.subtasks = List.of(READ_EVENTS);
		lookup.recommended = RoutePattern.DIRECT_TOOL;
		return lookup;
	}

	private Route select(Description description, Resources resources) {
		Route route = policy.select(description.build(), resources);
		assertThat(route.recommended()).isEqualTo(description.recommended);
		assertThat(route.confidence()).isEqualTo(description.confidence);
		assertThat(route.reason()).isNotBlank();
		assertThat(route.workflow() != null).isEqualTo(route.selected() == RoutePattern.WORKFLOW);
		assertThat(route.question() != null).isEqualTo(route.selected() == RoutePattern.CLARIFY);
		return route;
	}

	@ParameterizedTest
	@EnumSource
	void aRegisteredWorkflowWinsWhateverTheModelRecommends(RoutePattern recommended) {
		Description brief = dailyBrief();
		brief.subtasks = List.of(READ_MAIL, READ_EVENTS);
		brief.dynamic = true;
		brief.recommended = recommended;

		Route route = select(brief, ALL_WORKERS);

		if (recommended == RoutePattern.CLARIFY) {
			assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		}
		else {
			assertThat(route.selected()).isEqualTo(RoutePattern.WORKFLOW);
			assertThat(route.workflow()).isEqualTo("daily-brief");
		}
	}

	@Test
	void oneAgentWhenTheNextStepDependsOnWhatIsFound() {
		Description investigation = new Description();
		investigation.intent = Intent.MEETING_INVESTIGATION;
		investigation.subtasks = List.of(READ_EVENTS, new Subtask("read related mail", "gmail", false));
		investigation.dynamic = true;

		Route route = select(investigation, ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
		assertThat(route.reason()).isEqualTo("The next step depends on what is found");
	}

	@Test
	void multiAgentWhenEveryConditionHolds() {
		assertThat(select(review(), ALL_WORKERS).selected()).isEqualTo(RoutePattern.MULTI_AGENT);
	}

	@Test
	void noMultiAgentWithoutEveryWorker() {
		for (Set<Capability> workers : List.of(Set.<Capability>of(), Set.of(Capability.GMAIL))) {
			Route route = select(review(), new Resources(workers, true));

			assertThat(route.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
			assertThat(route.reason()).contains("not multi-agent, because a worker is missing");
		}
	}

	@Test
	void noMultiAgentWithoutBudget() {
		Route route = select(review(), new Resources(ALL_WORKERS.workers(), false));

		assertThat(route.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
		assertThat(route.reason()).contains("not multi-agent, because the budget is too small");
	}

	@Test
	void noMultiAgentWithOnlyOneIndependentSubtask() {
		Description review = review();
		review.subtasks = List.of(READ_MAIL, new Subtask("compare", "calendar", false));

		assertThat(select(review, ALL_WORKERS).selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
	}

	@Test
	void directToolForASingleRead() {
		assertThat(select(lookup(), ALL_WORKERS).selected()).isEqualTo(RoutePattern.DIRECT_TOOL);

		Description overruled = lookup();
		overruled.recommended = RoutePattern.MULTI_AGENT;
		assertThat(select(overruled, ALL_WORKERS).selected()).isEqualTo(RoutePattern.DIRECT_TOOL);
	}

	@Test
	void noDirectToolForTwoSourcesTwoStepsOrADynamicTask() {
		Description twoSources = lookup();
		twoSources.capabilities = List.of("gmail", "calendar");
		Description twoSteps = lookup();
		twoSteps.subtasks = List.of(READ_EVENTS, new Subtask("read one event", "calendar", false));
		Description dynamic = lookup();
		dynamic.dynamic = true;

		for (Description description : List.of(twoSources, twoSteps, dynamic)) {
			assertThat(select(description, ALL_WORKERS).selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
		}
	}

	@Test
	void refusesBeforeAnythingElse() {
		Description send = dailyBrief();
		send.intent = Intent.NOT_SUPPORTED;
		send.separateRequests = 2;
		send.confidence = 0.1;

		assertThat(select(send, ALL_WORKERS).selected()).isEqualTo(RoutePattern.DENY);
	}

	@ParameterizedTest
	@ValueSource(doubles = { 0, 0.3, 0.69, 0.6999 })
	void lowConfidenceNeverStartsAPattern(double confidence) {
		for (Description description : List.of(dailyBrief(), review(), lookup(), new Description())) {
			description.confidence = confidence;

			Route route = select(description, ALL_WORKERS);

			assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
			assertThat(route.reason()).isEqualTo("Confidence " + confidence + " is below 0.7");
			assertThat(route.question()).endsWith("?");
		}
	}

	@Test
	void confidenceAtTheLimitIsEnough() {
		Description brief = dailyBrief();
		brief.confidence = 0.7;

		assertThat(select(brief, ALL_WORKERS).selected()).isEqualTo(RoutePattern.WORKFLOW);
	}

	@Test
	void asksWhichOfTwoRequestsComesFirst() {
		Description two = dailyBrief();
		two.separateRequests = 2;

		Route route = select(two, ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(route.question()).isEqualTo("You asked for 2 things. Which one should I do first?");
	}

	@ParameterizedTest
	@CsvSource({ "UNCLEAR,CLARIFY", "UNCLEAR,WORKFLOW", "LOOKUP,CLARIFY" })
	void asksTheModelsQuestionWhenTheRequestIsUnclear(Intent intent, RoutePattern recommended) {
		Description unclear = dailyBrief();
		unclear.intent = intent;
		unclear.recommended = recommended;
		unclear.question = "Which Alpha meeting do you mean?";

		Route route = select(unclear, ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(route.question()).isEqualTo("Which Alpha meeting do you mean?");
	}

	@Test
	void asksWhenThereIsNoValidDescription() {
		Route route = policy.select(null, ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(route.recommended()).isNull();
		assertThat(route.confidence()).isNull();
		assertThat(route.reason()).isNotBlank();
		assertThat(route.question()).endsWith("?");
	}

}
