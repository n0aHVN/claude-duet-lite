package com.claudeduet.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.PromptTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** The simple baseline: answers a question with one model call over given emails and events. */
class EvidenceAnswerer {

	static final Set<String> SOURCES = Set.of("gmail", "calendar");

	private static final String UNKNOWN = "unknown";

	/** {@code unreadable} names the sources that could not be read. */
	record Question(String text, String now, JsonNode emails, JsonNode events, Set<String> unreadable) {
	}

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Answer(String status, String answer, List<String> sourceIds, List<String> missingSources) {

		boolean found() {
			return status.equals("answered");
		}

	}

	private final PromptTemplate template = PromptTemplate.load("evidence-answer", "v1");

	private final OutputValidator<Answer> validator = new OutputValidator<>(template.schema(), Answer.class);

	private final CheckedCall<Answer> call;

	EvidenceAnswerer(ModelClient model) {
		this.call = new CheckedCall<>(model, template, validator);
	}

	Outcome<Answer> answer(Question question) {
		// The entries stay JSON, so text inside an email cannot look like another entry.
		Map<String, String> values = Map.of("now", question.now(), "source_status", status(question.unreadable()),
				"emails", question.emails().toPrettyString(), "events", question.events().toPrettyString(), "question",
				question.text());
		return call.run(values, answer -> check(answer, question), ModelCallListener.NONE);
	}

	/** Checks an answer again without calling the model. */
	Result<Answer> check(String output, Question question) {
		return validator.validate(output, answer -> check(answer, question));
	}

	PromptTemplate template() {
		return template;
	}

	private static List<String> check(Answer answer, Question question) {
		List<String> errors = new ArrayList<>();
		if (answer.found()) {
			if (answer.answer().isBlank() || answer.answer().equals(UNKNOWN)) {
				errors.add("answer must hold the value when status is answered");
			}
			if (answer.sourceIds().isEmpty()) {
				errors.add("source_ids is empty; name the source of the answer or use not_found");
			}
			if (!ids(question.emails(), question.events()).containsAll(answer.sourceIds())) {
				errors.add("source_ids names an entry that was not given");
			}
		}
		else if (!answer.answer().equals(UNKNOWN) || !answer.sourceIds().isEmpty()) {
			errors.add("status is not_found, so answer must be unknown and source_ids empty");
		}
		if (!Set.copyOf(answer.missingSources()).equals(question.unreadable())) {
			errors.add("missing_sources must name exactly the sources that could not be read");
		}
		return errors;
	}

	static Set<String> ids(JsonNode emails, JsonNode events) {
		return Stream.concat(emails.valueStream(), events.valueStream())
			.map(entry -> entry.path("id").asString())
			.collect(Collectors.toSet());
	}

	private static String status(Set<String> unreadable) {
		return SOURCES.stream()
			.sorted()
			.map(source -> source + ": " + (unreadable.contains(source) ? "could not be read" : "read"))
			.collect(Collectors.joining("\n"));
	}

}
