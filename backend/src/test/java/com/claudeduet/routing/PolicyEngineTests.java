package com.claudeduet.routing;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.ConversationContext.Past;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.PolicyEngine.Route;
import com.claudeduet.routing.RequestAnalysis.Detail;
import com.claudeduet.routing.RequestAnalysis.Intent;
import com.claudeduet.routing.RequestAnalysis.Relation;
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

		private Relation relation = Relation.NEW;

		private boolean vagueReference;

		private List<String> refersTo = List.of();

		private List<Detail> details = List.of();

		private boolean presentState;

		private boolean sourceClear = true;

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
			return new RequestAnalysis(relation, vagueReference, refersTo, details, presentState, sourceClear, intent, capabilities,
					subtasks, workflow, dynamic, separateRequests, question, recommended, confidence);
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
		return select(description, List.of(), resources);
	}

	private Route select(Description description, List<KnownItem> named, Resources resources) {
		Route route = policy.select(description.build(), named, resources);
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
	void noMultiAgentForTwoPartsOfTheSameSource() {
		Description review = review();
		review.subtasks = List.of(READ_MAIL, new Subtask("read older mail", "gmail", true));
		Route route = select(review, ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
		assertThat(route.reason()).contains("not multi-agent, because all parts are about one source");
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

	@Test
	void anEventThatTheUserDescribesIsAWorkflow() {
		Description event = lookup();
		event.intent = Intent.OWN_EVENT;
		assertThat(select(event, List.of(EMAIL, EVENT), ALL_WORKERS).workflow()).isEqualTo("own-event");

		event.confidence = 0.1;
		assertThat(select(event, ALL_WORKERS).selected()).isEqualTo(RoutePattern.CLARIFY);
	}

	@Test
	void anEventFromAnEmailIsAWorkflowAlsoWhenSeveralEmailsFit() {
		Description event = lookup();
		event.intent = Intent.EMAIL_EVENT;

		assertThat(select(event, ALL_WORKERS).workflow()).isEqualTo("email-event");
		assertThat(select(event, List.of(EMAIL, EVENT), ALL_WORKERS).workflow()).isEqualTo("email-event");
	}

	@Test
	void aQuestionAboutTheCalendarStaysAQuestion() {
		assertThat(select(lookup(), ALL_WORKERS).selected()).isEqualTo(RoutePattern.DIRECT_TOOL);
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
		Route route = policy.select(null, List.of(), ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(route.recommended()).isNull();
		assertThat(route.confidence()).isNull();
		assertThat(route.reason()).isNotBlank();
		assertThat(route.question()).endsWith("?");
	}

	private static final KnownItem EMAIL = new KnownItem("S1",
			Evidence.email(null, 1, "m1", Instant.EPOCH, "Lan", null, Instant.EPOCH), "S1 …");

	private static final KnownItem EVENT = new KnownItem("S2",
			Evidence.event(null, 1, "e1", Instant.EPOCH, "Alpha", Instant.EPOCH, null, false), "S2 …");

	private static Description followUp(Detail... details) {
		Description followUp = lookup();
		followUp.relation = Relation.FOLLOW_UP;
		followUp.refersTo = List.of("S1");
		followUp.details = List.of(details);
		return followUp;
	}

	@Test
	void answersFromTheConversationWhenEveryDetailIsSaved() {
		Route sender = select(followUp(Detail.SENDER, Detail.TIME), List.of(EMAIL), ALL_WORKERS);
		assertThat(sender.selected()).isEqualTo(RoutePattern.ANSWER_FROM_CONTEXT);
		assertThat(sender.reason()).isEqualTo("The saved details answer this");

		assertThat(select(followUp(Detail.TITLE, Detail.START, Detail.END), List.of(EVENT), ALL_WORKERS).selected())
			.isEqualTo(RoutePattern.ANSWER_FROM_CONTEXT);
	}

	/** The source itself has no subject, so reading it again would not help. */
	@Test
	void aDetailThatTheSourceDoesNotHaveCountsAsSaved() {
		assertThat(select(followUp(Detail.SUBJECT), List.of(EMAIL), ALL_WORKERS).selected())
			.isEqualTo(RoutePattern.ANSWER_FROM_CONTEXT);
	}

	@Test
	void readsAgainWhenADetailIsNotSavedForEveryItem() {
		for (Route route : List.of(select(followUp(Detail.CONTENT), List.of(EMAIL), ALL_WORKERS),
				select(followUp(Detail.SENDER, Detail.CONTENT), List.of(EMAIL), ALL_WORKERS),
				select(followUp(Detail.SENDER), List.of(EMAIL, EVENT), ALL_WORKERS))) {
			assertThat(route.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
			assertThat(route.reason()).isEqualTo("An email or event of this conversation has to be read again");
		}
	}

	@Test
	void asksWhichOneWhenOneIsMeantAndSeveralFit() {
		Description when = followUp(Detail.TIME);
		when.vagueReference = true;

		Route route = select(when, List.of(EMAIL, EVENT), ALL_WORKERS);

		assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(route.reason()).isEqualTo("Several emails or events of this conversation fit");
		assertThat(route.question()).startsWith("Which one do you mean?\n- ").endsWith("\n- Alpha");

		when.question = "The budget or Alpha?";
		assertThat(select(when, List.of(EMAIL, EVENT), ALL_WORKERS).question()).isEqualTo("The budget or Alpha?");
	}

	/** The model picked S1, although the last reply named two emails. */
	@Test
	void aVagueReferenceMeansEveryItemOfItsKindInTheLastReply() {
		Evidence plan = Evidence.email(null, 2, "m2", Instant.EPOCH, "Hoa", "Plan", Instant.EPOCH);
		Evidence budget = Evidence.email(null, 1, "m1", Instant.EPOCH, "Lan", "Budget", Instant.EPOCH);
		ConversationContext two = ConversationContext.of(
				List.of(new Past("Show two", "Budget and plan", List.of(budget, plan, EVENT.evidence()))), LastReply.ANSWER,
				ZoneOffset.UTC);
		Description when = followUp(Detail.TIME);

		assertThat(when.build().named(two)).extracting(KnownItem::label).containsExactly("S1");
		when.vagueReference = true;
		assertThat(when.build().named(two)).extracting(KnownItem::label).containsExactly("S1", "S2");
		when.refersTo = List.of("S3");
		assertThat(when.build().named(two)).extracting(KnownItem::label).containsExactly("S3");
		when.refersTo = List.of();
		assertThat(when.build().named(two)).isEmpty();
	}

	@Test
	void aWiderTaskIsNotAskedForItsSource() {
		Description why = followUp();
		why.refersTo = List.of();
		why.intent = Intent.MEETING_INVESTIGATION;
		why.dynamic = true;
		why.sourceClear = false;

		assertThat(select(why, ALL_WORKERS).selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
	}

	@Test
	void answersAboutOneItemOrAboutAllOfThem() {
		Description when = followUp(Detail.TIME);
		assertThat(select(when, List.of(EMAIL, EVENT), ALL_WORKERS).selected()).isEqualTo(RoutePattern.ANSWER_FROM_CONTEXT);

		when.vagueReference = true;
		assertThat(select(when, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.ANSWER_FROM_CONTEXT);
	}

	/** A second review in one conversation names an email or event that the first one found. */
	@Test
	void aReviewStaysOneAfterAReplyAboutTheSameEmailOrEvent() {
		Description again = review();
		again.relation = Relation.FOLLOW_UP;
		again.refersTo = List.of("S1", "S2");
		again.details = List.of(Detail.CONTENT);
		List<KnownItem> named = List.of(EMAIL, EVENT);

		assertThat(select(again, named, ALL_WORKERS).selected()).isEqualTo(RoutePattern.MULTI_AGENT);
		assertThat(select(again, named, new Resources(ALL_WORKERS.workers(), false)).selected())
			.isEqualTo(RoutePattern.SINGLE_AGENT);

		again.recommended = RoutePattern.SINGLE_AGENT;
		assertThat(select(again, named, ALL_WORKERS).reason())
			.isEqualTo("An email or event of this conversation has to be read again");
	}

	/** The workers do not know the conversation, so they cannot know which email is meant. */
	@Test
	void comparingThatEmailWithTheCalendarIsNoReview() {
		Description compare = review();
		compare.refersTo = List.of("S1");
		compare.details = List.of(Detail.CONTENT);
		compare.vagueReference = true;

		assertThat(select(compare, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
	}

	@Test
	void neverAnswersAboutThePresentFromTheConversation() {
		Description newer = followUp(Detail.TIME);
		newer.presentState = true;

		assertThat(select(newer, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.DIRECT_TOOL);
	}

	@Test
	void asksWhereToLookWhenNoSourceIsNamed() {
		for (RoutePattern recommended : List.of(RoutePattern.CLARIFY, RoutePattern.DIRECT_TOOL)) {
			Description account = lookup();
			account.sourceClear = false;
			account.recommended = recommended;
			account.question = "In your email or your calendar?";

			Route route = select(account, ALL_WORKERS);

			assertThat(route.selected()).isEqualTo(RoutePattern.CLARIFY);
			assertThat(route.reason()).isEqualTo("The request names no source");
			assertThat(route.question()).isEqualTo("In your email or your calendar?");
		}
	}

	@Test
	void doubtsAndRefusalsComeBeforeTheConversation() {
		Description unsure = followUp(Detail.SENDER);
		unsure.confidence = 0.5;
		Description send = followUp(Detail.SENDER);
		send.intent = Intent.NOT_SUPPORTED;

		assertThat(select(unsure, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.CLARIFY);
		assertThat(select(send, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.DENY);
	}

	@Test
	void aReplyGoesToItsWorkflowWhateverTheConversationNames() {
		Description reply = followUp(Detail.CONTENT);
		reply.intent = Intent.EMAIL_REPLY;
		for (List<KnownItem> named : List.of(List.<KnownItem>of(), List.of(EMAIL), List.of(EMAIL, EMAIL))) {
			assertThat(select(reply, named, ALL_WORKERS).workflow()).isEqualTo("email-reply");
		}

		reply.confidence = 0.5;
		assertThat(select(reply, List.of(EMAIL), ALL_WORKERS).selected()).isEqualTo(RoutePattern.CLARIFY);
	}

	@Test
	void aNewEmailGoesToItsWorkflow() {
		Description email = new Description();
		email.intent = Intent.NEW_EMAIL;
		email.capabilities = List.of();

		assertThat(select(email, ALL_WORKERS).workflow()).isEqualTo("new-email");
		assertThat(select(email, List.of(EMAIL, EMAIL), ALL_WORKERS).workflow()).isEqualTo("new-email");

		email.confidence = 0.5;
		assertThat(select(email, ALL_WORKERS).selected()).isEqualTo(RoutePattern.CLARIFY);
	}

	@Test
	void theWorkOfTheEmailWatchIsNoRequest() {
		for (WorkflowRegistry.Workflow workflow : new WorkflowRegistry().withoutRequest()) {
			Description named = dailyBrief();
			named.workflow = workflow.name();

			assertThat(new WorkflowRegistry().all()).as("offered to the model").doesNotContain(workflow);
			assertThat(select(named, ALL_WORKERS).workflow()).isNotEqualTo(workflow.name());
		}
	}

	@Test
	void theLastResortNamesBothSources() {
		Description unclear = new Description();
		unclear.intent = Intent.UNCLEAR;
		Description lookup = lookup();
		lookup.recommended = RoutePattern.CLARIFY;

		for (Route route : List.of(policy.select(null, List.of(), ALL_WORKERS), select(unclear, ALL_WORKERS),
				select(lookup, ALL_WORKERS))) {
			assertThat(route.question()).contains("email", "calendar").endsWith("?");
		}
	}

	@Test
	void goesOnWithTheAgentWhenTheDetailsWereNotEnough() {
		Route first = select(followUp(Detail.SENDER), List.of(EMAIL), ALL_WORKERS);

		Route next = policy.withoutContext(first);

		assertThat(next.selected()).isEqualTo(RoutePattern.SINGLE_AGENT);
		assertThat(next.reason()).isEqualTo("The saved details did not answer this");
		assertThat(next.recommended()).isEqualTo(first.recommended());
	}

}
