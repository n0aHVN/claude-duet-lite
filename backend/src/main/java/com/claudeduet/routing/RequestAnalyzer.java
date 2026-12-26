package com.claudeduet.routing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
import com.claudeduet.routing.RequestAnalysis.Subtask;
import org.springframework.stereotype.Component;

import static com.claudeduet.routing.RequestAnalysis.NONE;

/** Describes what a request needs. The policy engine decides what to do with the description. */
@Component
public class RequestAnalyzer {

	private static final int MAX_SUBTASKS = 5;

	/** An earlier request and the question the app asked about it. */
	public record Earlier(String request, String question) {
	}

	private final PromptTemplate template = PromptTemplate.load("request-analysis", "v1");

	private final OutputValidator<RequestAnalysis> validator = new OutputValidator<>(template.schema(),
			RequestAnalysis.class);

	private final CheckedCall<RequestAnalysis> call;

	private final WorkflowRegistry workflows;

	public RequestAnalyzer(ModelClient model, WorkflowRegistry workflows) {
		this.call = new CheckedCall<>(model, template, validator);
		this.workflows = workflows;
	}

	/** For calls that belong to no run. */
	public Outcome<RequestAnalysis> analyze(String request, List<Earlier> earlier, ModelCallListener listener) {
		return analyze(request, earlier, listener, RunBudgets.defaults());
	}

	/** {@code earlier} is empty unless the request answers a question from the app; oldest first. */
	public Outcome<RequestAnalysis> analyze(String request, List<Earlier> earlier, ModelCallListener listener,
			RunBudget budget) {
		Map<String, String> values = Map.of("capabilities", capabilities(), "workflows", workflows(),
				"earlier_messages", conversation(earlier), "request", request);
		return call.run(values, this::check, listener, budget);
	}

	/** Checks an answer again without calling the model. */
	public Result<RequestAnalysis> check(String output) {
		return validator.validate(output, this::check);
	}

	public PromptTemplate template() {
		return template;
	}

	private List<String> check(RequestAnalysis analysis) {
		List<String> errors = new ArrayList<>();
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

	/** The earlier messages as text for a prompt, or "none". */
	static String conversation(List<Earlier> earlier) {
		return earlier.isEmpty() ? NONE : earlier.stream()
			.map(exchange -> "User: " + exchange.request() + "\nAssistant: " + exchange.question())
			.collect(Collectors.joining("\n"));
	}

}
