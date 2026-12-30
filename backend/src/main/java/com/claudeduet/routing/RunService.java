package com.claudeduet.routing;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.ApprovalService.Waiting;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.ContextAnswer;
import com.claudeduet.harness.ActiveRuns;
import com.claudeduet.harness.AgentLoop;
import com.claudeduet.harness.DirectLookup;
import com.claudeduet.harness.Outcome;
import com.claudeduet.harness.StepLog;
import com.claudeduet.llm.CannotContinueException;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.AppStoppingException;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.orchestrator.ReviewOrchestrator;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassageRepository;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.ProgressFile;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.RunStepRepository;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.PolicyEngine.Route;
import com.claudeduet.routing.RequestAnalysis.Relation;
import com.claudeduet.routing.WorkflowRegistry.Workflow;
import com.claudeduet.workflows.BriefWorkflow;
import com.claudeduet.workflows.EventWorkflow;
import com.claudeduet.workflows.NewEmailWorkflow;
import com.claudeduet.workflows.OwnEventWorkflow;
import com.claudeduet.workflows.ReplyWorkflow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Routes a saved message and ends its run. Every run ends with a status, also after an error. */
@Service
public class RunService {

	public static final String CLARIFICATION_ASKED = "CLARIFICATION_ASKED";

	static final String DECLINED = "DECLINED";

	static final String MODEL_FAILED = "MODEL_FAILED";

	/** One worker for each of these sources. */
	private static final Set<Capability> WORKERS = Set.of(Capability.GMAIL, Capability.CALENDAR);

	/** The reply is a question, so the next message can be the answer to it. */
	public static final Set<String> QUESTIONS = Set.of(CLARIFICATION_ASKED, Outcome.HANDED_OVER);

	/** The user can send the same message again after these. */
	public static final Set<String> TRY_AGAIN = Set.of(MODEL_FAILED, Outcome.OUT_OF_TIME,
			Outcome.INTERNAL_ERROR, Outcome.RETRIEVAL_FAILED, Outcome.STAGE_FAILED, Run.INTERRUPTED, Outcome.CANNOT_CONTINUE);

	/** {@code route} is null when the run has not ended, or when the model failed before a pattern was selected. */
	public record Result(Run run, RouteDecision route, List<Evidence> sources) {
	}

	private final RequestAnalyzer analyzer;

	private final PolicyEngine policy;

	private final ContextAnswer contextAnswer;

	private final DirectLookup lookup;

	private final AgentLoop agent;

	private final WorkflowRegistry workflows;

	private final BriefWorkflow brief;

	private final ReplyWorkflow reply;

	private final NewEmailWorkflow newEmail;

	private final EventWorkflow event;

	private final OwnEventWorkflow ownEvent;

	private final ReviewOrchestrator review;

	private final ApprovalService approvals;

	private final ModelCallRecorder recorder;

	private final RunBudgets budgets;

	private final RunRepository runs;

	private final RouteDecisionRepository routes;

	private final EvidenceRepository evidence;

	private final EvidencePassageRepository passages;

	private final RunStepRepository steps;

	private final ProgressFile progress;

	private final ActiveRuns active;

	private final AuditTrail audit;

	private final TransactionTemplate transaction;

	public RunService(RequestAnalyzer analyzer, PolicyEngine policy, ContextAnswer contextAnswer, DirectLookup lookup,
			AgentLoop agent, WorkflowRegistry workflows, BriefWorkflow brief, ReplyWorkflow reply, NewEmailWorkflow newEmail,
			EventWorkflow event, OwnEventWorkflow ownEvent,
			ReviewOrchestrator review, ApprovalService approvals, ModelCallRecorder recorder, RunBudgets budgets, RunRepository runs, RouteDecisionRepository routes,
			EvidenceRepository evidence, EvidencePassageRepository passages, RunStepRepository steps,
			ProgressFile progress, ActiveRuns active, AuditTrail audit, TransactionTemplate transaction) {
		this.analyzer = analyzer;
		this.policy = policy;
		this.contextAnswer = contextAnswer;
		this.lookup = lookup;
		this.agent = agent;
		this.workflows = workflows;
		this.brief = brief;
		this.reply = reply;
		this.newEmail = newEmail;
		this.event = event;
		this.ownEvent = ownEvent;
		this.review = review;
		this.approvals = approvals;
		this.recorder = recorder;
		this.budgets = budgets;
		this.runs = runs;
		this.routes = routes;
		this.evidence = evidence;
		this.passages = passages;
		this.steps = steps;
		this.progress = progress;
		this.active = active;
		this.audit = audit;
		this.transaction = transaction;
	}

	/**
	 * {@code run} is saved and still open. {@code context} is what was said before it. A run that was interrupted goes on
	 * after its last finished step.
	 * @throws RunActiveException when another request is handling this run
	 */
	public Result start(Run run, ConversationContext context) {
		StepLog log = active.start(run.getId()).orElseThrow(RunActiveException::new);
		try {
			// Another request can have ended it a moment ago
			Run current = runs.findById(run.getId()).orElseThrow();
			if (current.getStatus() != null) {
				return ended(current);
			}
			if (log.size() > 0) {
				audit.resumed(run.getId(), log.size());
			}
			return handle(run, context, budgets.start(log, run.getStartedAt()));
		}
		finally {
			active.end(run.getId());
		}
	}

	/** What a run that has ended gave. */
	public Result ended(Run run) {
		return new Result(run, routes.findById(run.getId()).orElse(null),
				evidence.findByKeyRunIdInOrderByKeyPosition(List.of(run.getId())));
	}

	private Result handle(Run run, ConversationContext context, RunBudget budget) {
		String request = run.getRequest();
		RequestAnalysis analysis = null;
		Route route = null;
		Outcome outcome = null;
		try {
			// Null when both answers were invalid; the policy engine then asks the user.
			Set<Waiting> waiting = approvals.waitingKinds(run.getConversationId());
			analysis = analyzer.analyze(request, context, waiting, recorder.forRun(run.getId()), budget).value();
			List<KnownItem> named = (analysis != null) ? analysis.named(context) : List.of();
			route = policy.select(analysis, named, new Resources(WORKERS, budgets.hasRoomForReview(budget)));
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
			else if (route.selected() == RoutePattern.WORKFLOW) {
				Workflow workflow = workflows.find(route.workflow()).orElseThrow();
				outcome = switch (workflow.name()) {
					case WorkflowRegistry.EMAIL_REPLY -> reply.run(run, before, named, budget);
					case WorkflowRegistry.EMAIL_EVENT -> event.run(run, before, named, budget);
					// These two get no part of the conversation, because that can hold words of emails
					case WorkflowRegistry.OWN_EVENT -> ownEvent.run(run, before != ConversationContext.NEW, budget);
					case WorkflowRegistry.NEW_EMAIL -> newEmail.run(run, before != ConversationContext.NEW, budget);
					default -> brief.run(run, new BriefWorkflow.Task(workflow.name(), workflow.skill(),
							workflow.capabilities().contains(Capability.CALENDAR)), budget);
				};
			}
			else if (route.selected() == RoutePattern.MULTI_AGENT) {
				outcome = review.run(run, earlier, budget);
			}
			if (route.selected() == RoutePattern.SINGLE_AGENT) {
				outcome = agent.run(run.getId(), request, before, named, budget);
			}
		}
		catch (ModelException ex) {
			return end(run, route, failure(ex));
		}
		catch (CannotContinueException ex) {
			return end(run, route, new Outcome(Status.FAILED, Outcome.CANNOT_CONTINUE,
					"The app was updated since this was interrupted, so I cannot continue it. Please ask again."));
		}
		catch (AppStoppingException ex) {
			// The run stays open and can be continued
			throw ex;
		}
		catch (RuntimeException ex) {
			end(run, route, new Outcome(Status.FAILED, Outcome.INTERNAL_ERROR, "Something went wrong. Please try again."));
			throw ex;
		}
		return end(run, route, switch (route.selected()) {
			case ANSWER_FROM_CONTEXT, DIRECT_TOOL, SINGLE_AGENT, WORKFLOW, MULTI_AGENT -> outcome;
			case CLARIFY -> new Outcome(Status.COMPLETED, CLARIFICATION_ASKED, route.question());
			case DENY -> new Outcome(Status.COMPLETED, DECLINED,
					"I cannot do that. I never forward or delete emails, invite people, or change or delete events in your calendar.");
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
		Result result = transaction.execute(state -> {
			// A question comes from the model, and PostgreSQL cannot store the character NUL.
			run.end(outcome.status(), outcome.stopReason(), outcome.reply().replace("\0", ""));
			Run ended = runs.save(run);
			if (outcome.draft() != null) {
				approvals.save(ended, outcome.draft());
			}
			evidence.saveAll(outcome.evidence());
			passages.saveAll(outcome.passages());
			steps.deleteProgressOf(run.getId());
			RouteDecision decision = (route != null) ? routes.save(new RouteDecision(run.getId(), route.recommended(),
					route.selected(), route.workflow(), route.confidence(), route.reason())) : null;
			return new Result(ended, decision, outcome.evidence());
		});
		progress.delete(run.getId());
		return result;
	}

}
