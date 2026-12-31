package com.claudeduet.watch;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.common.UserClock;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.workflows.BriefFacts;
import com.claudeduet.workflows.BriefFacts.Mail;
import org.springframework.stereotype.Component;

/** Lets the model write one short text for each email of an hourly message. Everything else is written by {@link WatchText}. */
@Component
class UpdateWriter {

	/** The model is asked for 300, because it counts badly. */
	private static final int MAX_TEXT = 450;

	private static final String LABELS = "\\s*\\[?\\bE\\d+\\b\\]?:?";

	record Item(String label, String text) {
	}

	/** The answer of the model. */
	record Written(List<Item> emails) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Written[" + emails.size() + "]";
		}

	}

	private final CheckedCall<Written> call;

	UpdateWriter(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("hourly-update", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Written.class));
	}

	/**
	 * By label. Empty when the model twice gave nothing that passes the checks.
	 * @throws com.claudeduet.llm.ModelException when it gave no answer, or a limit is reached
	 */
	Optional<Map<String, String>> write(List<Mail> emails, String language, Instant now, ZoneId zone, ModelCallListener listener,
			RunBudget budget) {
		Map<String, String> values = Map.of("language", language, "now", UserClock.describe(now, zone), "emails",
				BriefFacts.forModel(emails, zone));
		Set<String> labels = emails.stream().map(Mail::label).collect(Collectors.toSet());
		return Optional.ofNullable(call.run(values, written -> check(written, labels), listener, budget).value())
			.map(written -> written.emails().stream().collect(Collectors.toMap(Item::label, item -> clean(item.text()))));
	}

	/** The user does not know the labels. */
	private static String clean(String text) {
		return text.replaceAll(LABELS, "").strip();
	}

	private static List<String> check(Written written, Set<String> labels) {
		List<String> errors = new ArrayList<>();
		Set<String> seen = new HashSet<>();
		for (Item item : written.emails()) {
			if (!labels.contains(item.label()) || !seen.add(item.label())) {
				errors.add("emails must hold each given label exactly once and no other");
			}
			else if (clean(item.text()).isEmpty() || item.text().length() > MAX_TEXT) {
				errors.add(item.label() + ": text must have 1 to 300 characters");
			}
		}
		if (seen.size() < labels.size()) {
			errors.add("emails misses " + labels.stream().filter(label -> !seen.contains(label)).sorted().toList());
		}
		return errors.stream().distinct().toList();
	}

}
