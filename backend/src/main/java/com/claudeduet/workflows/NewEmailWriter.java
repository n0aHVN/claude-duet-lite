package com.claudeduet.workflows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import org.springframework.stereotype.Component;

/** Lets the model write subject and text of a new email, or say why it cannot. It never decides about the address. */
@Component
class NewEmailWriter {

	static final String NONE = "none";

	enum Action {

		WRITE, ASK_WHAT, USE_CARD, NEEDS_MAILBOX, NOT_POSSIBLE

	}

	/** {@code person} is null when the model named none. Subject and text are "none" for every action except {@code WRITE}. */
	record Written(Action action, String person, String subject, String text) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Written[" + action + "]";
		}

	}

	private final CheckedCall<Written> call;

	NewEmailWriter(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("email-writing", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Written.class));
	}

	/** {@code cardWaits} is whether a card for a new email can be approved right now. Empty after two wrong answers. */
	Optional<Written> write(Map<String, String> values, boolean cardWaits, ModelCallListener listener, RunBudget budget) {
		return Optional.ofNullable(call.run(values, written -> check(written, values, cardWaits), listener, budget).value())
			.map(written -> new Written(written.action(), isNone(written.person()) ? null : written.person().strip(),
					written.subject().strip(), written.text().strip()));
	}

	private static List<String> check(Written written, Map<String, String> values, boolean cardWaits) {
		List<String> errors = new ArrayList<>();
		if (written.action() != Action.WRITE) {
			if (!isNone(written.subject()) || !isNone(written.text())) {
				errors.add("subject and text must be none unless action is WRITE");
			}
			if (written.action() == Action.USE_CARD && !cardWaits) {
				errors.add("USE_CARD is only possible when card is waiting");
			}
			return errors;
		}
		if (isNone(written.text()) || !ApprovalService.isText(written.text().strip())) {
			errors.add("text must hold the email, with 1 to " + ApprovalService.MAX_TEXT + " characters");
		}
		if (isNone(written.subject()) || !ApprovalService.isSubject(written.subject().strip())) {
			errors.add("subject must have 1 to " + ApprovalService.MAX_SUBJECT + " characters in one line");
		}
		// With a person or an address the change can be the recipient
		boolean sameRecipient = isNone(written.person()) && !values.get("request").contains("@");
		if (sameRecipient && written.text().strip().equalsIgnoreCase(values.get("current_text").strip())
				&& written.subject().strip().equalsIgnoreCase(values.get("current_subject").strip())) {
			errors.add("subject and text are the same as before, so make the change that the user asked for");
		}
		return errors;
	}

	private static boolean isNone(String text) {
		return text.isBlank() || text.strip().equalsIgnoreCase(NONE);
	}

}
