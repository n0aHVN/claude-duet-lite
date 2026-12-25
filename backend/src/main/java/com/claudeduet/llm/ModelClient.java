package com.claudeduet.llm;

import java.math.BigDecimal;
import java.util.List;

import tools.jackson.databind.JsonNode;

/** Sends messages to a language model and returns its text, unchecked. */
public interface ModelClient {

	record Message(String role, String content) {
	}

	/** {@code costUsd} is null when the provider does not report it. */
	record Reply(String content, String modelId, int inputTokens, int outputTokens, BigDecimal costUsd) {
	}

	/** Makes one attempt; callers decide on retries. */
	Reply complete(List<Message> messages, String schemaName, JsonNode schema);

	/** The model that is asked for this schema. A reply names the one that answered. */
	default String modelId(String schemaName) {
		return "unknown";
	}

}
