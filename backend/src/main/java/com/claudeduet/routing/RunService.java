package com.claudeduet.routing;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.ContextAnswer;
import com.claudeduet.harness.AgentLoop;
import com.claudeduet.harness.DirectLookup;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.PolicyEngine.Route;
import com.claudeduet.routing.RequestAnalysis.Relation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Routes a saved message and ends its run. Every run ends with a status, also after an error. */
@Service
public class RunService {

	public static final String CLARIFICATION_ASKED = "CLARIFICATION_ASKED";

	static final String DECLINED = "DECLINED";

	static final String PATTERN_NOT_AVAILABLE = "PATTERN_NOT_AVAILABLE";

	static final String MODEL_FAILED = "MODEL_FAILED";

	/** The reply is a question, so the next message can be the answer to it. */
	public static final Set<String> QUESTIONS = Set.of(CLARIFICATION_ASKED, Outcome.HANDED_OVER);

	/** The user can send the same message again after these. */
	public static final Set<String> TRY_AGAIN = Set.of(MODEL_FAILED, Outcome.OUT_OF_TIME,
			Outcome.INTERNAL_ERROR, Outcome.RETRIEVAL_FAILED);

	/** {@code route} is null when the run has not ended, or when the model failed before a pattern was selected. */
	public record Result(Run run, RouteDecision route) {
	}

	private final RequestAnalyzer analyzer;

	private final PolicyEngine policy;

	private final ContextAnswer contextAnswer;

	private final DirectLookup lookup;

	private final AgentLoop agent;

	private final ModelCallRecorder recorder;

	private final RunBudgets budgets;

	private final RunRepository runs;

	private final RouteDecisionRepository routes;

	private final EvidenceRepository evidence;

	private final TransactionTemplate transaction;

	public RunService(RequestAnalyzer analyzer, PolicyEngine policy, ContextAnswer contextAnswer, DirectLookup lookup,
			AgentLoop agent, ModelCallRecorder recorder, RunBudgets budgets, RunRepository runs, RouteDecisionRepository routes,
			EvidenceRepository evidence, TransactionTemplate transaction) {
		this.analyzer = analyzer;
		this.policy = policy;
		this.contextAnswer = contextAnswer;
		this.lookup = lookup;
		this.agent = agent;
		this.recorder = recorder;
		this.budgets = budgets;
		this.runs = runs;
		this.routes = routes;
		this.evidence = evidence;
		this.transaction = transaction;
	}

	/** {@code run} is saved and still open. {@code context} is what was said before it. */
	public Result start(Run run, ConversationContext context) {
		RunBudget budget = budgets.start();
		String request = run.getRequest();
		Route route = null;
		Outcome outcome = null;
		try {
			// Null when both answers were invalid; the policy engine then asks the user.
			RequestAnalysis analysis = analyzer.analyze(request, context, recorder.forRun(run.getId()), budget).value();
			List<KnownItem> named = (analysis != null) ? analysis.named(context) : List.of();
			// No workers exist before CDL-21 and CDL-22.
			route = policy.select(analysis, named, Resources.NO_WORKERS);
			// A new subject must not be mixed up with the one before it.
			ConversationContext before = (analysis == null || analysis.relation() == Relation.NEW) ? ConversationContext.NEW
					: context;
			String earlier = before.messages();
			if (route.selected() == RoutePattern.ANSWER_FROM_CONTEXT) {
				Optional<Outcome> known = contextAnswer.run(run.getId(), named, request, earlier, budget);
				if (known.isPresent()) {
					outcome = known.get();
				}
				else {
					route = policy.withoutContext(route);
				}
			}
			else if (route.selected() == RoutePattern.DIRECT_TOOL) {
				outcome = lookup.run(run.getId(), source(analysis), request, earlier, budget);
			}
			if (route.selected() == RoutePattern.SINGLE_AGENT) {
				outcome = agent.run(run.getId(), request, before, named, budget);
			}
		}
		catch (ModelException ex) {
			return end(run, route, failure(ex));
		}
		catch (RuntimeException ex) {
			end(run, route, new Outcome(Status.FAILED, Outcome.INTERNAL_ERROR, "Something went wrong. Please try again."));
			throw ex;
		}
		return end(run, route, switch (route.selected()) {
			case ANSWER_FROM_CONTEXT, DIRECT_TOOL, SINGLE_AGENT -> outcome;
			case CLARIFY -> new Outcome(Status.COMPLETED, CLARIFICATION_ASKED, route.question());
			case DENY -> new Outcome(Status.COMPLETED, DECLINED,
					"I cannot do that. I never send or delete emails, change or delete events, or invite people.");
			// CDL-16 and CDL-21 replace this for the patterns that they build.
			case WORKFLOW, MULTI_AGENT -> new Outcome(Status.FAILED, PATTERN_NOT_AVAILABLE,
					"I understood the request, but this kind of task is not available yet.");
		});
	}

	/** The policy engine selects a direct lookup only for exactly one registered capability. */
	private static SourceType source(RequestAnalysis analysis) {
		return SourceType.valueOf(analysis.requiredCapabilities().getFirst().toUpperCase(Locale.ROOT));
	}

	private static Outcome failure(ModelException ex) {
		return switch (ex.getReason()) {
			case OUT_OF_TIME -> new Outcome(Status.LIMIT_REACHED, Outcome.OUT_OF_TIME,
					"This took too long, so I stopped. Please try again.");
			case STEP_LIMIT, TOKEN_LIMIT, COST_LIMIT -> new Outcome(Status.LIMIT_REACHED, ex.getReason().name(),
					"This needed more than one question may use, so I stopped. Please ask for less at once.");
			default -> new Outcome(Status.FAILED, MODEL_FAILED, "I could not handle this request: " + ex.getMessage());
		};
	}

	private Result end(Run run, Route route, Outcome outcome) {
		return transaction.execute(state -> {
			// A question comes from the model, and PostgreSQL cannot store the character NUL.
			run.end(outcome.status(), outcome.stopReason(), outcome.reply().replace("\0", ""));
			Run ended = runs.save(run);
			evidence.saveAll(outcome.evidence());
			RouteDecision decision = (route != null) ? routes.save(new RouteDecision(run.getId(), route.recommended(),
					route.selected(), route.workflow(), route.confidence(), route.reason())) : null;
			return new Result(ended, decision);
		});
	}

}
