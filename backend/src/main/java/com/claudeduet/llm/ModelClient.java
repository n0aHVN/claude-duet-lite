package com.claudeduet.llm;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import tools.jackson.databind.JsonNode;

/** Sends messages to a language model and returns its text, unchecked. */
public interface ModelClient {

	record Message(String role, String content) {
	}

	/** {@code costUsd} is null when the provider does not report it. */
	record Reply(String content, String modelId, int inputTokens, int outputTokens, BigDecimal costUsd) {
	}

	/** Makes one attempt; only {@link CheckedCall} repeats it. */
	Reply complete(List<Message> messages, String schemaName, JsonNode schema);

	/** The most time that one attempt can take. */
	default Duration longestAttempt() {
		return Duration.ZERO;
	}

	/** The model that is asked for this schema. A reply names the one that answered. */
	default String modelId(String schemaName) {
		return "unknown";
	}

}
