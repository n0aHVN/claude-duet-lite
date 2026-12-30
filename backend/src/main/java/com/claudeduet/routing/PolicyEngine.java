package com.claudeduet.routing;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.routing.RequestAnalysis.Detail;
import com.claudeduet.routing.RequestAnalysis.Intent;
import com.claudeduet.routing.RequestAnalysis.Subtask;
import com.claudeduet.routing.WorkflowRegistry.Workflow;
import org.springframework.stereotype.Component;

import static com.claudeduet.routing.RequestAnalysis.NONE;

/**
 * Selects the pattern for a request with fixed rules and no model. Refusing and asking come first, so an unclear
 * request can never start a pattern. The model's recommendation is recorded but does not decide.
 */
@Component
public class PolicyEngine {

	/** A starting value; CDL-20 measures whether to change it. */
	static final double MIN_CONFIDENCE = 0.7;

	private static final int MIN_INDEPENDENT_SUBTASKS = 2;

	/** The last resort, when the model wrote no question. */
	private static final String ANYTHING = "I can look in your email and your calendar. What should I find or prepare, and"
			+ " for which day, person or meeting?";

	/** What this run may use for a multi-agent path. Code fills it in, never a request or a model answer. */
	public record Resources(Set<Capability> workers, boolean budgetForWorkers) {
	}

	private static final String NO_NEW_EMAIL = "I cannot write to a new address yet. I can answer an email that you received.";

	/** {@code workflow} is set only for WORKFLOW. {@code question} is what CLARIFY asks, or what DENY says instead of its usual text. */
	public record Route(RoutePattern recommended, RoutePattern selected, String workflow, Double confidence,
			String reason, String question) {
	}

	private final WorkflowRegistry workflows;

	public PolicyEngine(WorkflowRegistry workflows) {
		this.workflows = workflows;
	}

	/**
	 * {@code analysis} is null when the model gave no valid description. {@code named} are the known emails and events that
	 * it refers to.
	 */
	public Route select(RequestAnalysis analysis, List<KnownItem> named, Resources resources) {
		if (analysis == null) {
			return new Route(null, RoutePattern.CLARIFY, null, null, "The model gave no valid description of the request",
					"I could not work out what you need. " + ANYTHING);
		}
		if (analysis.intent() == Intent.NOT_SUPPORTED) {
			return route(analysis, RoutePattern.DENY, "The app never does what is asked for");
		}
		Optional<String> doubt = doubt(analysis);
		if (doubt.isPresent()) {
			return new Route(analysis.recommendedPattern(), RoutePattern.CLARIFY, null, analysis.confidence(),
					doubt.get(), question(analysis));
		}
		if (analysis.intent() == Intent.NEW_EMAIL) {
			return new Route(analysis.recommendedPattern(), RoutePattern.DENY, null, analysis.confidence(),
					"A new email is not available yet", NO_NEW_EMAIL);
		}
		// It finds its email itself, also when the conversation names several.
		if (analysis.intent() == Intent.EMAIL_REPLY) {
			return workflow(analysis, WorkflowRegistry.EMAIL_REPLY);
		}
		if (analysis.vagueReference() && named.size() > 1 && !analysis.presentState()) {
			return new Route(analysis.recommendedPattern(), RoutePattern.CLARIFY, null, analysis.confidence(),
					"Several emails or events of this conversation fit", whichOne(analysis, named));
		}
		// How things are now can only be read again.
		if (!named.isEmpty() && !analysis.presentState() && !asksForReview(analysis)) {
			return areSaved(analysis.details(), named)
					? route(analysis, RoutePattern.ANSWER_FROM_CONTEXT, "The saved details answer this")
					: route(analysis, RoutePattern.SINGLE_AGENT, "An email or event of this conversation has to be read again");
		}
		Optional<Workflow> workflow = workflows.find(analysis.knownWorkflow());
		if (workflow.isPresent()) {
			return workflow(analysis, workflow.get().name());
		}
		String whyNotMultiAgent = "";
		List<Subtask> independent = analysis.subtasks().stream().filter(Subtask::independent).toList();
		if (independent.size() >= MIN_INDEPENDENT_SUBTASKS) {
			if (!independent.stream().allMatch(subtask -> hasWorker(subtask, resources))) {
				whyNotMultiAgent = "; not multi-agent, because a worker is missing";
			}
			else if (independent.stream().map(Subtask::capability).distinct().count() < MIN_INDEPENDENT_SUBTASKS) {
				// Each worker reads one source, so two parts of the same one are work for one agent
				whyNotMultiAgent = "; not multi-agent, because all parts are about one source";
			}
			else if (!resources.budgetForWorkers()) {
				whyNotMultiAgent = "; not multi-agent, because the budget is too small";
			}
			else {
				return route(analysis, RoutePattern.MULTI_AGENT,
						independent.size() + " independent subtasks, with workers and budget available");
			}
		}
		if (isSingleRead(analysis)) {
			return route(analysis, RoutePattern.DIRECT_TOOL, "One read of one source is enough");
		}
		return route(analysis, RoutePattern.SINGLE_AGENT,
				(analysis.requiresDynamicExecution() ? "The next step depends on what is found"
						: "No workflow does this and one read is not enough") + whyNotMultiAgent);
	}

	/** The route after the saved details did not answer the request after all. */
	public Route withoutContext(Route route) {
		return new Route(route.recommended(), RoutePattern.SINGLE_AGENT, null, route.confidence(),
				"The saved details did not answer this", null);
	}

	/**
	 * A request for a review stays one when an earlier reply named the same email or event. "That email" does not, because
	 * the workers do not know the conversation.
	 */
	private static boolean asksForReview(RequestAnalysis analysis) {
		return analysis.recommendedPattern() == RoutePattern.MULTI_AGENT && !analysis.vagueReference()
				&& analysis.subtasks().stream().filter(Subtask::independent).map(Subtask::capability).distinct()
					.count() >= MIN_INDEPENDENT_SUBTASKS;
	}

	private static boolean areSaved(List<Detail> details, List<KnownItem> named) {
		return named.stream().map(item -> item.evidence().getSourceType()).allMatch(source -> details.stream()
			.allMatch(detail -> isSaved(detail, source)));
	}

	/** A detail that the source did not have counts as saved: reading it again would not help. */
	private static boolean isSaved(Detail detail, SourceType source) {
		return switch (detail) {
			case SENDER, SUBJECT -> source == SourceType.GMAIL;
			case TIME -> true;
			case TITLE, START, END -> source == SourceType.CALENDAR;
			case CONTENT -> false;
		};
	}

	private static Optional<String> doubt(RequestAnalysis analysis) {
		if (analysis.intent() == Intent.UNCLEAR) {
			return Optional.of("The request is unclear");
		}
		if (analysis.separateRequests() > 1) {
			return Optional.of("The message holds " + analysis.separateRequests() + " separate requests");
		}
		// Written this way round, so that a value that is not a number is a doubt too.
		if (!(analysis.confidence() >= MIN_CONFIDENCE)) {
			return Optional.of("Confidence " + analysis.confidence() + " is below " + MIN_CONFIDENCE);
		}
		// A wider task looks in several sources anyway.
		if (!analysis.sourceClear() && analysis.intent() == Intent.LOOKUP) {
			return Optional.of("The request names no source");
		}
		if (analysis.recommendedPattern() == RoutePattern.CLARIFY) {
			return Optional.of("The request is unclear");
		}
		return Optional.empty();
	}

	/** The model's question when it wrote one, because it can name details of the request. */
	private static String question(RequestAnalysis analysis) {
		if (!analysis.question().equals(NONE)) {
			return analysis.question();
		}
		if (analysis.separateRequests() > 1) {
			return "You asked for " + analysis.separateRequests() + " things. Which one should I do first?";
		}
		return switch (analysis.intent()) {
			case DAILY_BRIEF -> "Do you want an overview of today's meetings and emails, or something else?";
			case MEETING_INVESTIGATION -> "Which meeting do you mean, and what do you want to know about it?";
			case LOOKUP -> "Where should I look: in your email or in your calendar?";
			default -> ANYTHING;
		};
	}

	private static String whichOne(RequestAnalysis analysis, List<KnownItem> named) {
		if (!analysis.question().equals(NONE)) {
			return analysis.question();
		}
		return "Which one do you mean?" + named.stream()
			.map(item -> (item.evidence().getSourceType() == SourceType.GMAIL) ? item.evidence().getSubject()
					: item.evidence().getTitle())
			.map(name -> "\n- " + ((name == null) ? "(without a title)" : name))
			.collect(Collectors.joining());
	}

	private static boolean hasWorker(Subtask subtask, Resources resources) {
		return resources.workers().stream().anyMatch(worker -> worker.id().equals(subtask.capability()));
	}

	private static boolean isSingleRead(RequestAnalysis analysis) {
		return !analysis.requiresDynamicExecution() && analysis.subtasks().size() <= 1
				&& Set.copyOf(analysis.requiredCapabilities()).size() == 1;
	}

	private static Route workflow(RequestAnalysis analysis, String name) {
		return new Route(analysis.recommendedPattern(), RoutePattern.WORKFLOW, name, analysis.confidence(),
				"The registered workflow " + name + " does this", null);
	}

	private static Route route(RequestAnalysis analysis, RoutePattern selected, String reason) {
		return new Route(analysis.recommendedPattern(), selected, null, analysis.confidence(), reason, null);
	}

}
