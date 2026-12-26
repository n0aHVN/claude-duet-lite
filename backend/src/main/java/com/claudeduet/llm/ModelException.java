package com.claudeduet.llm;

import java.time.Duration;

import com.claudeduet.llm.ModelClient.Reply;

/** A model call gave no usable answer. The message is safe to show: no key, prompt or email text. */
public class ModelException extends RuntimeException {

	public enum Reason {

		NOT_CONFIGURED, REJECTED, RATE_LIMITED, REFUSED, CUT_OFF, UNAVAILABLE,
		/** The model failed too often and is left alone for a moment; it was not called. */
		CIRCUIT_OPEN,
		/** Too little time was left in the run to start the call. */
		OUT_OF_TIME,
		/** The next call would pass a limit of the run, so it was not made. */
		STEP_LIMIT, TOKEN_LIMIT, COST_LIMIT,
		/** The provider named a reason to stop that is not in {@link ModelClient.StopReason}. */
		UNKNOWN_STOP

	}

	private final Reason reason;

	private final transient Reply reply;

	private final Duration retryAfter;

	public ModelException(Reason reason, String message) {
		this(reason, message, null);
	}

	public ModelException(Reason reason, String message, Reply reply) {
		this(reason, message, reply, null);
	}

	public ModelException(Reason reason, String message, Reply reply, Duration retryAfter) {
		super(message);
		this.reason = reason;
		this.reply = reply;
		this.retryAfter = retryAfter;
	}

	public Reason getReason() {
		return reason;
	}

	/** Whether the same call can work a moment later. */
	public boolean isTemporary() {
		return reason == Reason.RATE_LIMITED || reason == Reason.UNAVAILABLE;
	}

	/** The wait that the provider asked for, or null. */
	public Duration getRetryAfter() {
		return retryAfter;
	}

	/** Model, tokens and cost of an unusable answer, without its text. Null when the provider sent no answer. */
	public Reply getReply() {
		return reply;
	}

}
