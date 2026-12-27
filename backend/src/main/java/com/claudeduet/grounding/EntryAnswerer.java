package com.claudeduet.grounding;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.persistence.Evidence;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Lets the model answer a request from given entries. An answer counts only when it names entries that were given. */
public final class EntryAnswerer {

	private static final String NONE = "none";

	private static final int MAX_ANSWER = 2000;

	/** What the model wrote, after the checks. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	public record Answer(String status, String answer, List<String> sourceIds) {

		/** False when the entries do not contain the answer. */
		public boolean found() {
			return status.equals("answered");
		}

		/** What this answer claims, and how many of its sources are among the given entries. */
		public Claim claim() {
			return found() ? Claim.ANSWERED : Claim.NOT_FOUND;
		}

		public int proven(FoundEntries entries) {
			return (int) ids().stream().filter(entries.ids()::contains).count();
		}

		private List<String> ids() {
			return sourceIds.stream().distinct().toList();
		}

		/** The text for the user. The program writes the source lines. */
		public String withSources(FoundEntries entries) {
			return answer.strip() + ids().stream()
				.map(id -> "\n- " + entries.sourceLine(id))
				.collect(Collectors.joining("", "\n\nSources:", ""));
		}

		/** One row for each source line, in the same order. */
		public List<Evidence> evidence(UUID runId, FoundEntries entries) {
			List<String> ids = ids();
			return IntStream.range(0, ids.size()).mapToObj(i -> entries.evidence(runId, i + 1, ids.get(i))).toList();
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Answer[" + status + "]";
		}

	}

	private final CheckedCall<Answer> call;

	public EntryAnswerer(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("lookup-answer", "v2");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	/**
	 * {@code context} holds now, source, earlier_messages and request. {@code period} says in words where the entries come
	 * from. Returns null when the model twice gave no answer that these entries can prove.
	 */
	public Answer answer(Map<String, String> context, String period, FoundEntries entries, ModelCallListener listener,
			RunBudget budget) {
		Map<String, String> data = new LinkedHashMap<>(context);
		data.put("period", period);
		data.put("entries", entries.forModel());
		return call.run(data, given -> check(given, entries), listener, budget).value();
	}

	private static List<String> check(Answer answer, FoundEntries entries) {
		List<String> errors = new ArrayList<>();
		if (!answer.found()) {
			if (!answer.sourceIds().isEmpty() || !isNone(answer.answer())) {
				errors.add("status is not_found, so answer must be none and source_ids empty");
			}
			return errors;
		}
		if (isNone(answer.answer())) {
			errors.add("answer must hold the answer when status is answered");
		}
		if (answer.answer().length() > MAX_ANSWER) {
			errors.add("answer is longer than " + MAX_ANSWER + " characters");
		}
		if (answer.sourceIds().isEmpty()) {
			errors.add("source_ids is empty; name the entries that the answer uses, or use not_found");
		}
		if (!entries.ids().containsAll(answer.sourceIds())) {
			errors.add("source_ids names an entry that was not given");
		}
		return errors;
	}

	private static boolean isNone(String text) {
		return text.isBlank() || text.strip().equalsIgnoreCase(NONE);
	}

}
