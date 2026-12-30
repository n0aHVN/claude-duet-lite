package com.claudeduet.workflows;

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

/** Lets the model write the text of a reply, or say why it cannot. It never decides about recipient, subject or sending. */
@Component
class ReplyWriter {

	static final String NONE = "none";

	enum Action {

		WRITE, ASK_WHAT, USE_CARD, NOT_POSSIBLE

	}

	/** {@code text} is "none" for every action except {@code WRITE}. */
	record Written(Action action, String text) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Written[" + action + "]";
		}

	}

	private final CheckedCall<Written> call;

	ReplyWriter(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("reply-writing", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Written.class));
	}

	/** {@code cardWaits} is whether a card can be approved right now. Empty when the model twice gave a wrong answer. */
	Optional<Written> write(Map<String, String> values, boolean cardWaits, ModelCallListener listener, RunBudget budget) {
		return Optional.ofNullable(call.run(values, written -> check(written, cardWaits, values.get("current_text")), listener, budget).value())
			.map(written -> new Written(written.action(), written.text().strip()));
	}

	private static List<String> check(Written written, boolean cardWaits, String current) {
		String text = written.text().strip();
		boolean none = text.isEmpty() || text.equalsIgnoreCase(NONE);
		if (written.action() == Action.WRITE) {
			if (none || text.length() > ApprovalService.MAX_TEXT || text.indexOf('\0') >= 0) {
				return List.of("text must hold the reply, with 1 to " + ApprovalService.MAX_TEXT + " characters");
			}
			return (current != null && text.equalsIgnoreCase(current.strip()))
					? List.of("text is the same as current_text, so make the change that the user asked for") : List.of();
		}
		if (written.action() == Action.USE_CARD && !cardWaits) {
			return List.of("USE_CARD is only possible when card is waiting");
		}
		return none ? List.of() : List.of("text must be none unless action is WRITE");
	}

}
