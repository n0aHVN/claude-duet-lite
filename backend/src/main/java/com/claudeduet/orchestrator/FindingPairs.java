package com.claudeduet.orchestrator;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Lets the model say which finding about emails and which about the calendar speak about the same meeting, and whether they
 * agree. It returns labels and fixed words only, so it cannot write anything into the report.
 */
@Component
class FindingPairs {

	private static final int MAX_PAIRS = 10;

	enum Relation {

		AGREE, DISAGREE

	}

	enum About {

		TIME, PLACE, STATE

	}

	/** {@code email} and {@code event} are labels of findings, such as E1 and C1. */
	record Pair(String email, String event, About about, Relation relation) {
	}

	record Answer(List<Pair> pairs) {
	}

	private final CheckedCall<Answer> call;

	FindingPairs(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("review-pairs", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	/**
	 * Empty when the findings could not be compared: the model failed, gave two invalid answers, or a limit was reached. The
	 * findings are still worth showing then.
	 */
	Optional<List<Pair>> compare(WorkerResult emails, WorkerResult events, ModelCallListener listener, RunBudget budget) {
		Map<String, String> values = Map.of("emails", forModel(emails), "events", forModel(events));
		try {
			return Optional.ofNullable(call.run(values, answer -> errors(answer, labels(emails), labels(events)), listener, budget)
				.value()).map(Answer::pairs);
		}
		catch (ModelException ex) {
			return Optional.empty();
		}
	}

	private static List<String> errors(Answer answer, Set<String> emails, Set<String> events) {
		List<String> errors = new ArrayList<>();
		if (answer.pairs().size() > MAX_PAIRS) {
			errors.add("pairs must have at most " + MAX_PAIRS + " entries");
		}
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < answer.pairs().size(); i++) {
			Pair pair = answer.pairs().get(i);
			String place = "pairs[" + i + "]";
			if (!emails.contains(pair.email())) {
				errors.add(place + ".email must be a label of the email findings");
			}
			if (!events.contains(pair.event())) {
				errors.add(place + ".event must be a label of the calendar findings");
			}
			if (!seen.add(pair.email() + " " + pair.event() + " " + pair.about())) {
				errors.add(place + " repeats an entry with the same labels and the same about");
			}
		}
		return errors;
	}

	private static Set<String> labels(WorkerResult result) {
		return result.findings().stream().map(Checked::label).collect(Collectors.toSet());
	}

	/** JSON, so that text of an email cannot look like another finding. */
	private static String forModel(WorkerResult result) {
		ArrayNode all = JsonMapper.shared().createArrayNode();
		for (Checked finding : result.findings()) {
			ObjectNode one = all.addObject();
			one.put("label", finding.label());
			one.put("statement", finding.finding().statement());
			one.put("uncertain", finding.finding().uncertain());
			ArrayNode sources = one.putArray("sources");
			finding.finding().sources().stream().distinct().map(result.items()::details).forEach(sources::add);
		}
		return all.toPrettyString();
	}

}
