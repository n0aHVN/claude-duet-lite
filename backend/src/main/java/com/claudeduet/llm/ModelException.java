package com.claudeduet.llm;

import com.claudeduet.llm.ModelClient.Reply;

/** A model call gave no usable answer. The message is safe to show: no key, prompt or email text. */
public class ModelException extends RuntimeException {

	public enum Reason {

		NOT_CONFIGURED, REJECTED, RATE_LIMITED, REFUSED, CUT_OFF, UNAVAILABLE

	}

	private final Reason reason;

	private final transient Reply reply;

	public ModelException(Reason reason, String message) {
		this(reason, message, null);
	}

	public ModelException(Reason reason, String message, Reply reply) {
		super(message);
		this.reason = reason;
		this.reply = reply;
	}

	public Reason getReason() {
		return reason;
	}

	/** Model, tokens and cost of an unusable answer, without its text. Null when the provider sent no answer. */
	public Reply getReply() {
		return reply;
	}

}
