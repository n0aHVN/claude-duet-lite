package com.claudeduet.routing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.approval.ApprovalService.Waiting;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.routing.RequestAnalysis.Intent;
import com.claudeduet.routing.RequestAnalysis.Relation;
import com.claudeduet.routing.RequestAnalysis.Subtask;
import org.springframework.stereotype.Component;

import static com.claudeduet.routing.RequestAnalysis.NONE;

/** Describes what a request needs. The policy engine decides what to do with the description. */
@Component
public class RequestAnalyzer {

	private static final int MAX_SUBTASKS = 5;

	private final PromptTemplate template = PromptTemplate.load("request-analysis", "v8");

	private final OutputValidator<RequestAnalysis> validator = new OutputValidator<>(template.schema(),
			RequestAnalysis.class);

	private final CheckedCall<RequestAnalysis> call;

	private final WorkflowRegistry workflows;

	public RequestAnalyzer(ModelClient model, WorkflowRegistry workflows) {
		this.call = new CheckedCall<>(model, template, validator);
		this.workflows = workflows;
	}

	/** For calls that belong to no run. */
	public Outcome<RequestAnalysis> analyze(String request, ConversationContext context, ModelCallListener listener) {
		return analyze(request, context, Set.of(), listener, RunBudgets.defaults());
	}

	/** {@code waiting} are the kinds of cards in the conversation that wait for the user. */
	public Outcome<RequestAnalysis> analyze(String request, ConversationContext context, Set<Waiting> waiting,
			ModelCallListener listener, RunBudget budget) {
		Map<String, String> values = Map.of("capabilities", capabilities(), "workflows", workflows(),
				"last_reply", context.lastReply().name().toLowerCase(Locale.ROOT), "conversation",
				context.messagesWithItems(), "waiting_card", waitingCard(waiting), "request", request);
		return call.run(values, analysis -> check(analysis, context), listener, budget);
	}

	private static String waitingCard(Set<Waiting> waiting) {
		return waiting.isEmpty() ? NONE : waiting.stream().sorted().map(kind -> switch (kind) {
			case REPLY -> "reply";
			case NEW_EMAIL -> "new email";
			case EVENTS_FROM_EMAILS -> "events from emails";
			case OWN_EVENTS -> "events from the user's message";
		}).collect(Collectors.joining(" and "));
	}

	/** Checks an answer again without calling the model. */
	public Result<RequestAnalysis> check(String output, ConversationContext context) {
		return validator.validate(output, analysis -> check(analysis, context));
	}

	public PromptTemplate template() {
		return template;
	}

	private List<String> check(RequestAnalysis analysis, ConversationContext context) {
		List<String> errors = new ArrayList<>(checkRelation(analysis, context));
		List<String> registered = Arrays.stream(Capability.values()).map(Capability::id).toList();
		if (!registered.containsAll(analysis.requiredCapabilities())) {
			errors.add("required_capabilities may only hold " + registered);
		}
		if (analysis.subtasks().size() > MAX_SUBTASKS) {
			errors.add("subtasks may hold at most " + MAX_SUBTASKS + " entries");
		}
		for (Subtask subtask : analysis.subtasks()) {
			if (subtask.name().isBlank()) {
				errors.add("subtasks.name is empty");
			}
			if (!analysis.requiredCapabilities().contains(subtask.capability())) {
				errors.add("every subtasks.capability must be listed in required_capabilities");
			}
		}
		if (!analysis.knownWorkflow().equals(NONE) && workflows.find(analysis.knownWorkflow()).isEmpty()) {
			errors.add("known_workflow must be a registered workflow or none");
		}
		if (analysis.separateRequests() < 1) {
			errors.add("separate_requests must be 1 or more");
		}
		if (analysis.question().isBlank()) {
			errors.add("question is empty; write one question or none");
		}
		if (analysis.intent() == Intent.UNCLEAR && analysis.question().equals(NONE)) {
			errors.add("question must be given when intent is UNCLEAR");
		}
		if (analysis.confidence() < 0 || analysis.confidence() > 1) {
			errors.add("confidence must be from 0 to 1");
		}
		return errors.stream().distinct().toList();
	}

	private static List<String> checkRelation(RequestAnalysis analysis, ConversationContext context) {
		List<String> errors = new ArrayList<>();
		if (analysis.relation() != Relation.NEW && context.exchanges().isEmpty()) {
			errors.add("relation must be NEW, because there is no conversation yet");
		}
		if (!context.items().stream().map(KnownItem::label).toList().containsAll(analysis.refersTo())) {
			errors.add("refers_to may only hold labels from the Items lines of the conversation");
		}
		if (analysis.relation() == Relation.NEW && !analysis.refersTo().isEmpty()) {
			errors.add("refers_to must be empty when relation is NEW");
		}
		if (analysis.refersTo().isEmpty() != analysis.details().isEmpty()) {
			errors.add("details must name what the request asks about the items in refers_to, and be empty without them");
		}
		if (!analysis.sourceClear() && analysis.question().equals(NONE)) {
			errors.add("source_clear is false but question is none: set source_clear to true when the user already named where to"
					+ " look, otherwise ask it in question");
		}
		return errors;
	}

	private static String capabilities() {
		return Arrays.stream(Capability.values())
			.map(capability -> "- " + capability.id() + ": " + capability.description())
			.collect(Collectors.joining("\n"));
	}

	private String workflows() {
		return workflows.all()
			.stream()
			.map(workflow -> "- " + workflow.name() + ": " + workflow.description())
			.collect(Collectors.joining("\n"));
	}

}
