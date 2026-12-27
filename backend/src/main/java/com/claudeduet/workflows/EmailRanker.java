package com.claudeduet.workflows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.grounding.Passages;
import com.claudeduet.grounding.Passages.Passage;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.workflows.BriefFacts.Mail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Lets the model rank emails by the rubric of the Skill, all in one call. Code checks that the quotes are real. */
@Component
public class EmailRanker {

	/** The model is asked for 150, because it counts badly. */
	private static final int MAX_REASON = 200;

	private static final int HASH = 12;

	record Item(String label, String quote, String reason, boolean uncertain, boolean suspicious, String priority) {
	}

	/** The answer of the model. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Ranked(List<Item> emails) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Ranked[" + emails.size() + "]";
		}

	}

	private final PromptTemplate template = PromptTemplate.load("email-ranking", "v1");

	private final CheckedCall<Ranked> call;

	EmailRanker(ModelClient model) {
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Ranked.class));
	}

	/** Changes when the rubric or the prompt changes, so that old rankings are not used with new rules. */
	String version(String rubric) {
		return PromptTemplate.sha256(rubric + '\0' + template.sha256()).substring(0, HASH);
	}

	/**
	 * By label. {@code context} holds rubric, now, meetings and request. Empty when the model twice gave no ranking that
	 * passes the checks.
	 */
	public Optional<Map<String, Ranking>> rank(Map<String, String> context, List<Mail> emails, String shown,
			ModelCallListener listener, RunBudget budget) {
		Map<String, String> values = new HashMap<>(context);
		values.put("emails", shown);
		Map<String, Mail> byLabel = emails.stream().collect(Collectors.toMap(Mail::label, mail -> mail));
		return Optional.ofNullable(call.run(values, ranked -> check(ranked, byLabel), listener, budget).value())
			.map(ranked -> ranked.emails()
				.stream()
				.collect(Collectors.toMap(Item::label, item -> ranking(item, byLabel.get(item.label())))));
	}

	private static List<String> check(Ranked ranked, Map<String, Mail> emails) {
		List<String> errors = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (Item item : ranked.emails()) {
			Mail email = emails.get(item.label());
			if (email == null || !seen.add(item.label())) {
				errors.add("emails must hold each given label exactly once and no other");
				continue;
			}
			if (item.reason().isBlank() || item.reason().length() > MAX_REASON) {
				errors.add(item.label() + ": reason must be one short sentence of at most 150 characters");
			}
			boolean low = item.priority().equals("low");
			if (item.suspicious() && !low) {
				errors.add(item.label() + ": priority must be low when suspicious is true");
			}
			if (!low && Passages.find(item.quote(), email.shownText()).isEmpty()) {
				errors.add(item.label() + ": quote does not occur in the text of this email; copy the words exactly");
			}
		}
		if (seen.size() < emails.size()) {
			errors.add("emails misses " + emails.keySet().stream().filter(label -> !seen.contains(label)).sorted().toList());
		}
		return errors.stream().distinct().toList();
	}

	/** The place is saved only for an opened email, because a preview is another text. */
	private static Ranking ranking(Item item, Mail email) {
		Optional<Passage> passage = email.opened() ? Passages.find(item.quote(), email.shownText()) : Optional.empty();
		return new Ranking(Priority.valueOf(item.priority().toUpperCase()), item.reason().strip(), item.uncertain(),
				item.suspicious(), passage.map(Passage::start).orElse(null), passage.map(Passage::length).orElse(null));
	}

}
