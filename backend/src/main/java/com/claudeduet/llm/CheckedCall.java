package com.claudeduet.llm;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelCallListener.Status;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.OutputValidator.Result;

/**
 * Calls the model with one prompt and checks the answer. An invalid answer is sent back once with its errors. This is
 * the only place that repeats a model call: after a temporary failure, within the budget of the run.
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
		return new Execution(rules, listener, budget).run(new ArrayList<>(template.render(values)));
	}

	/** One use of the prompt, with its retries and its correction. */
	private final class Execution {

		private final String schemaName = template.name().replace('-', '_');

		private final Function<T, List<String>> rules;

		private final ModelCallListener listener;

		private final RunBudget budget;

		private int tries;

		private Execution(Function<T, List<String>> rules, ModelCallListener listener, RunBudget budget) {
			this.rules = rules;
			this.listener = listener;
			this.budget = budget;
		}

		private Outcome<T> run(List<Message> messages) {
			if (!budget.hasTimeFor(model.longestAttempt())) {
				throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to ask the model");
			}
			List<Attempt<T>> attempts = new ArrayList<>();
			while (true) {
				Attempt<T> attempt = answer(List.copyOf(messages));
				attempts.add(attempt);
				if (attempt.validation().valid() || attempts.size() == MAX_ATTEMPTS
						|| !budget.hasTimeFor(model.longestAttempt())) {
					return new Outcome<>(List.copyOf(attempts));
				}
				messages.add(new Message("assistant", attempt.reply().content()));
				messages.add(new Message("user", "A program checked your answer and found these errors:\n- "
						+ String.join("\n- ", attempt.validation().errors())
						+ "\nReturn the whole corrected JSON object. The rules and the data have not changed."));
			}
		}

		/** Tries again after temporary failures. When no try is left, the last failure is reported. */
		private Attempt<T> answer(List<Message> messages) {
			int retries = 0;
			while (true) {
				try {
					return call(messages);
				}
				catch (ModelException ex) {
					Optional<Duration> wait = ex.isTemporary()
							? budget.takeRetry(retries++, ex.getRetryAfter(), model.longestAttempt()) : Optional.empty();
					if (wait.isEmpty() || !pause(wait.get())) {
						throw ex;
					}
				}
			}
		}

		private Attempt<T> call(List<Message> messages) {
			tries++;
			long start = System.nanoTime();
			Reply reply;
			try {
				reply = model.complete(messages, schemaName, template.schema());
			}
			catch (ModelException ex) {
				String modelId = (ex.getReply() != null) ? ex.getReply().modelId() : model.modelId(schemaName);
				listener.onCall(new ModelCall(template, modelId, ex.getReply(), Status.FAILED, ex.getReason().name(),
						millisSince(start), tries));
				throw ex;
			}
			long duration = millisSince(start);
			Result<T> validation = validator.validate(reply.content(), rules);
			listener.onCall(new ModelCall(template, reply.modelId(), reply,
					validation.valid() ? Status.VALID : Status.INVALID,
					validation.valid() ? null : validation.failedAt().name(), duration, tries));
			return new Attempt<>(reply, validation);
		}

	}

	/** False when the thread was asked to stop. */
	private static boolean pause(Duration wait) {
		try {
			Thread.sleep(wait);
			return true;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private static long millisSince(long start) {
		return Duration.ofNanos(System.nanoTime() - start).toMillis();
	}

}
