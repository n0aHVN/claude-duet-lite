package com.claudeduet.llm;

import com.claudeduet.llm.ModelClient.Reply;

/** Is told about every model call, including the failed ones. */
@FunctionalInterface
public interface ModelCallListener {

	/** For calls that belong to no run, such as the prompt samples. */
	ModelCallListener NONE = call -> {
	};

	enum Status {

		VALID, INVALID, FAILED

	}

	/**
	 * {@code errorCode} is null for a valid answer. {@code reply} is null when the provider sent none; it can
	 * hold email text, so it must not be stored or logged as a whole. {@code number} counts the tries of one checked
	 * call from 1, with its correction.
	 */
	record ModelCall(PromptTemplate prompt, String model, Reply reply, Status status, String errorCode,
			long durationMs, int number) {
	}

	void onCall(ModelCall call);

}
