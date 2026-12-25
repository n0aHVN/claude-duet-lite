package com.claudeduet.routing;

import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import com.claudeduet.llm.ModelException;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.PolicyEngine.Route;
import com.claudeduet.routing.RequestAnalyzer.Earlier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates a run, routes it and ends it. Every run ends with a status, also after an error. */
@Service
public class RunService {

	static final String CLARIFICATION_ASKED = "CLARIFICATION_ASKED";

	static final String DECLINED = "DECLINED";

	static final String PATTERN_NOT_AVAILABLE = "PATTERN_NOT_AVAILABLE";

	static final String MODEL_FAILED = "MODEL_FAILED";

	static final String INTERNAL_ERROR = "INTERNAL_ERROR";

	/** Keeps the prompt bounded when questions and answers go on and on. */
	private static final int MAX_EARLIER = 5;

	/** {@code route} is null when the model failed, because then no pattern was selected. */
	public record Result(Run run, RouteDecision route) {
	}

	private final RequestAnalyzer analyzer;

	private final PolicyEngine policy;

	private final ModelCallRecorder recorder;

	private final RunRepository runs;

	private final RouteDecisionRepository routes;

	private final TransactionTemplate transaction;

	public RunService(RequestAnalyzer analyzer, PolicyEngine policy, ModelCallRecorder recorder, RunRepository runs,
			RouteDecisionRepository routes, TransactionTemplate transaction) {
		this.analyzer = analyzer;
		this.policy = policy;
		this.recorder = recorder;
		this.runs = runs;
		this.routes = routes;
		this.transaction = transaction;
	}

	/** {@code previousRunId} is null, or the run whose question this request answers. */
	public Result start(UUID userId, String request, UUID previousRunId) {
		List<Earlier> earlier = earlier(userId, previousRunId);
		Run run = runs.save(new Run(userId, request, previousRunId));
		RequestAnalysis analysis;
		try {
			// Null when both answers were invalid; the policy engine then asks the user.
			analysis = analyzer.analyze(request, earlier, recorder.forRun(run.getId())).value();
		}
		catch (ModelException ex) {
			return end(run, null, Status.FAILED, MODEL_FAILED, "I could not handle this request: " + ex.getMessage());
		}
		catch (RuntimeException ex) {
			end(run, null, Status.FAILED, INTERNAL_ERROR, "Something went wrong. Please try again.");
			throw ex;
		}
		// No workers exist before CDL-21 and CDL-22.
		Route route = policy.select(analysis, Resources.NO_WORKERS);
		return switch (route.selected()) {
			case CLARIFY -> end(run, route, Status.COMPLETED, CLARIFICATION_ASKED, route.question());
			case DENY -> end(run, route, Status.COMPLETED, DECLINED,
					"I cannot do that. I never send or delete emails, change or delete events, or invite people.");
			// CDL-15 and CDL-16 replace this for the patterns that they build.
			case WORKFLOW, SINGLE_AGENT, MULTI_AGENT, DIRECT_TOOL -> end(run, route, Status.FAILED,
					PATTERN_NOT_AVAILABLE, "I understood the request, but this kind of task is not available yet.");
		};
	}

	/** Follows the questions back to the original request. Returns the oldest first. */
	private List<Earlier> earlier(UUID userId, UUID previousRunId) {
		LinkedList<Earlier> earlier = new LinkedList<>();
		UUID next = previousRunId;
		while (next != null) {
			Run previous = runs.findByIdAndUserId(next, userId)
				.filter(run -> CLARIFICATION_ASKED.equals(run.getStopReason()))
				.orElseThrow(InvalidPreviousRunException::new);
			if (earlier.size() == MAX_EARLIER) {
				// Drops a middle one: the original request says what the task is.
				earlier.removeFirst();
			}
			earlier.addFirst(new Earlier(previous.getRequest(), previous.getReply()));
			next = previous.getPreviousRunId();
		}
		return List.copyOf(earlier);
	}

	private Result end(Run run, Route route, Status status, String stopReason, String reply) {
		return transaction.execute(state -> {
			// A question comes from the model, and PostgreSQL cannot store the character NUL.
			run.end(status, stopReason, reply.replace("\0", ""));
			Run ended = runs.save(run);
			RouteDecision decision = (route != null) ? routes.save(new RouteDecision(run.getId(), route.recommended(),
					route.selected(), route.workflow(), route.confidence(), route.reason())) : null;
			return new Result(ended, decision);
		});
	}

}
