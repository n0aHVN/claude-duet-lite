package com.claudeduet.llm;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelCallListener.Status;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.OutputValidator.Result;

/** Calls the model with one prompt and checks the answer. An invalid answer is sent back once with its errors. */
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

	/** {@code rules} returns the errors of an answer that already follows the schema. */
	public Outcome<T> run(Map<String, String> values, Function<T, List<String>> rules, ModelCallListener listener) {
		List<Message> messages = new ArrayList<>(template.render(values));
		List<Attempt<T>> attempts = new ArrayList<>();
		while (true) {
			Attempt<T> attempt = call(List.copyOf(messages), rules, listener);
			attempts.add(attempt);
			if (attempt.validation().valid() || attempts.size() == MAX_ATTEMPTS) {
				return new Outcome<>(List.copyOf(attempts));
			}
			messages.add(new Message("assistant", attempt.reply().content()));
			messages.add(new Message("user", "A program checked your answer and found these errors:\n- "
					+ String.join("\n- ", attempt.validation().errors())
					+ "\nReturn the whole corrected JSON object. The rules and the data have not changed."));
		}
	}

	private Attempt<T> call(List<Message> messages, Function<T, List<String>> rules, ModelCallListener listener) {
		String schemaName = template.name().replace('-', '_');
		long start = System.nanoTime();
		Reply reply;
		try {
			reply = model.complete(messages, schemaName, template.schema());
		}
		catch (ModelException ex) {
			String modelId = (ex.getReply() != null) ? ex.getReply().modelId() : model.modelId(schemaName);
			listener.onCall(new ModelCall(template, modelId, ex.getReply(), Status.FAILED, ex.getReason().name(),
					millisSince(start)));
			throw ex;
		}
		long duration = millisSince(start);
		Result<T> validation = validator.validate(reply.content(), rules);
		listener.onCall(new ModelCall(template, reply.modelId(), reply,
				validation.valid() ? Status.VALID : Status.INVALID,
				validation.valid() ? null : validation.failedAt().name(), duration));
		return new Attempt<>(reply, validation);
	}

	private static long millisSince(long start) {
		return Duration.ofNanos(System.nanoTime() - start).toMillis();
	}

}
