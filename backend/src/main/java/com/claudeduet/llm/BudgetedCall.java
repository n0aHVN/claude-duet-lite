package com.claudeduet.llm;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Function;

import com.claudeduet.llm.CheckedCall.Attempt;
import com.claudeduet.llm.ModelCallListener.ModelCall;
import com.claudeduet.llm.ModelCallListener.Status;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.OutputValidator.Result;

/**
 * Model calls with one prompt in one run. The only place that makes and repeats them: it asks the budget before each
 * call, tries again after a temporary failure, and charges and reports every call.
 */
public final class BudgetedCall {

	/** Characters of a token, on the safe side also for Vietnamese and JSON. */
	private static final int CHARACTERS = 3;

	private final ModelClient model;

	private final PromptTemplate prompt;

	private final ModelCallListener listener;

	private final RunBudget budget;

	/** Whether each answer is a step of an agent. */
	private final boolean agent;

	private int tries;

	/** Size of the last request as the provider counted it, and its characters. */
	private int lastTokens;

	private int lastCharacters;

	public BudgetedCall(ModelClient model, PromptTemplate prompt, ModelCallListener listener, RunBudget budget,
			boolean agent) {
		this.model = model;
		this.prompt = prompt;
		this.listener = listener;
		this.budget = budget;
		this.agent = agent;
	}

	/** Why this request must not be sent now, or empty. */
	public Optional<Reason> blocked(Request request) {
		return blocked(1, request);
	}

	/** The same, but leaves room for one more call with this request, its answer and another answer. */
	public Optional<Reason> blockedWithAnswer(Request request) {
		return blocked(2, request);
	}

	private Optional<Reason> blocked(int calls, Request request) {
		if (!budget.hasTimeFor(model.longestAttempt())) {
			return Optional.of(Reason.OUT_OF_TIME);
		}
		int output = (request.maxOutputTokens() > 0) ? request.maxOutputTokens() : model.maxOutputTokens();
		// The second call repeats the first request and its answer.
		int size = (calls == 1) ? input(request) + output : 2 * input(request) + 3 * output;
		return budget.blocks(calls, size, agent);
	}

	/**
	 * Sends the request and checks the answer. Tries again after temporary failures; when no try is left, the last failure
	 * is reported.
	 * @throws ModelException also when a limit of the run does not allow the call
	 */
	public <T> Attempt<T> ask(Request request, Function<Reply, Result<T>> check) {
		Optional<Reply> saved = budget.saved().next(prompt);
		if (saved.isPresent()) {
			tries++;
			count(request, saved.get());
			step();
			return new Attempt<>(saved.get(), check.apply(saved.get()));
		}
		budget.saved().takeDiscarded().forEach(budget::charge);
		Optional<Reason> blocked = blocked(request);
		if (blocked.isPresent()) {
			throw new ModelException(blocked.get(), explain(blocked.get()));
		}
		int retries = 0;
		while (true) {
			try {
				return call(request, check);
			}
			catch (ModelException ex) {
				Optional<Duration> wait = (ex.isTemporary() && blocked(request).isEmpty())
						? budget.takeRetry(retries++, ex.getRetryAfter(), model.longestAttempt()) : Optional.empty();
				if (wait.isEmpty() || !pause(wait.get())) {
					throw ex;
				}
			}
		}
	}

	private static String explain(Reason limit) {
		return switch (limit) {
			case OUT_OF_TIME -> "There was not enough time left to ask the model";
			case STEP_LIMIT -> "The run has used all its steps";
			case TOKEN_LIMIT -> "The run has used all its tokens";
			default -> "The run has used all its money";
		};
	}

	private <T> Attempt<T> call(Request request, Function<Reply, Result<T>> check) {
		tries++;
		long start = System.nanoTime();
		Reply reply;
		try {
			reply = model.complete(request);
		}
		catch (ModelException ex) {
			Integer step = null;
			if (ex.getReply() != null) {
				budget.charge(ex.getReply());
				step = step();
			}
			String modelId = (ex.getReply() != null) ? ex.getReply().modelId() : model.modelId(request.name());
			listener.onCall(new ModelCall(prompt, modelId, ex.getReply(), Status.FAILED, ex.getReason().name(),
					millisSince(start), tries, step));
			throw ex;
		}
		long duration = millisSince(start);
		count(request, reply);
		Result<T> result = check.apply(reply);
		listener.onCall(new ModelCall(prompt, reply.modelId(), reply, result.valid() ? Status.VALID : Status.INVALID,
				result.valid() ? null : result.failedAt().name(), duration, tries, step()));
		budget.saved().save(prompt, reply);
		return new Attempt<>(reply, result);
	}

	private void count(Request request, Reply reply) {
		budget.charge(reply);
		lastTokens = reply.inputTokens();
		lastCharacters = characters(request);
	}

	private Integer step() {
		return agent ? budget.takeStep() : null;
	}

	/** The last counted size plus what was added since, or an estimate of the whole request. */
	private int input(Request request) {
		int characters = characters(request);
		return (lastTokens > 0 && characters >= lastCharacters)
				? lastTokens + (characters - lastCharacters) / CHARACTERS : characters / CHARACTERS;
	}

	private static int characters(Request request) {
		int sum = 0;
		for (Message message : request.messages()) {
			sum += message.content().length();
			for (ToolCall call : message.toolCalls()) {
				sum += call.name().length() + call.arguments().length();
			}
		}
		for (ModelClient.Tool tool : request.tools()) {
			sum += tool.description().length() + tool.parameters().toString().length();
		}
		return sum + ((request.schema() != null) ? request.schema().toString().length() : 0);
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
