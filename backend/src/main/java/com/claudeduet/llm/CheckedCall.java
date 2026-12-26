package com.claudeduet.llm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.llm.ModelClient.ToolChoice;
import com.claudeduet.llm.OutputValidator.Result;

/**
 * Calls the model with one prompt and checks the answer. An invalid answer is sent back once with its errors, when the
 * budget of the run still allows it.
 */
public class CheckedCall<T> {

	private static final int MAX_ATTEMPTS = 2;

	public record Attempt<T>(Reply reply, Result<T> validation) {
	}

	public record Outcome<T>(List<Attempt<T>> attempts) {

		public Attempt<T> last() {
			return attempts.getLast();
		}

		public boolean valid() {
			return last().validation().valid();
		}

		/** Null when the last answer was invalid too. */
		public T value() {
			return last().validation().value();
		}

	}

	private final ModelClient model;

	private final PromptTemplate template;

	private final OutputValidator<T> validator;

	public CheckedCall(ModelClient model, PromptTemplate template, OutputValidator<T> validator) {
		this.model = model;
		this.template = template;
		this.validator = validator;
	}

	/** For calls that belong to no run. */
	public Outcome<T> run(Map<String, String> values, Function<T, List<String>> rules, ModelCallListener listener) {
		return run(values, rules, listener, RunBudgets.defaults());
	}

	/** {@code rules} returns the errors of an answer that already follows the schema. */
	public Outcome<T> run(Map<String, String> values, Function<T, List<String>> rules, ModelCallListener listener,
			RunBudget budget) {
		return run(new Request(template.render(values), schemaName(), template.schema(), List.of(), ToolChoice.NONE, 0), rules,
				new BudgetedCall(model, template, listener, budget, false));
	}

	/**
	 * The last answer of an agent: the prompt comes after what was said and read before, and its rules replace the first
	 * message. The model keeps the list of tools, but may not use it.
	 */
	public Outcome<T> runAfter(List<Message> history, List<Tool> tools, int maxOutputTokens, Map<String, String> values,
			Function<T, List<String>> rules, ModelCallListener listener, RunBudget budget) {
		List<Message> prompt = template.render(values);
		List<Message> messages = new ArrayList<>(history);
		messages.set(0, prompt.getFirst());
		messages.addAll(prompt.subList(1, prompt.size()));
		return run(new Request(messages, schemaName(), template.schema(), tools, ToolChoice.NONE, maxOutputTokens), rules,
				new BudgetedCall(model, template, listener, budget, true));
	}

	private String schemaName() {
		return template.name().replace('-', '_');
	}

	private Outcome<T> run(Request first, Function<T, List<String>> rules, BudgetedCall call) {
		List<Attempt<T>> attempts = new ArrayList<>();
		Request request = first;
		while (true) {
			Attempt<T> attempt = call.ask(request, reply -> validator.validate(reply.content(), rules));
			attempts.add(attempt);
			List<Message> messages = new ArrayList<>(request.messages());
			messages.add(new Message("assistant", attempt.reply().content()));
			messages.add(new Message("user", "A program checked your answer and found these errors:\n- "
					+ String.join("\n- ", attempt.validation().errors())
					+ "\nReturn the whole corrected JSON object. The rules and the data have not changed."));
			request = request.with(messages);
			if (attempt.validation().valid() || attempts.size() == MAX_ATTEMPTS || call.blocked(request).isPresent()) {
				return new Outcome<>(List.copyOf(attempts));
			}
		}
	}

}
