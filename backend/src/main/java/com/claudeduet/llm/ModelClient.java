package com.claudeduet.llm;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import tools.jackson.databind.JsonNode;

/** Sends messages to a language model and returns its text or the tools that it asks for, unchecked. */
public interface ModelClient {

	/** One tool that the model asks for. {@code arguments} is JSON written by the model and not checked. */
	record ToolCall(String id, String name, String arguments) {

		/** Without the arguments, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "ToolCall[" + name + "]";
		}

	}

	/** A tool as the model sees it. {@code parameters} is a JSON schema. */
	record Tool(String name, String description, JsonNode parameters) {
	}

	/** {@code toolCallId} is set only in the result of a tool, {@code toolCalls} only in an answer that asks for tools. */
	record Message(String role, String content, List<ToolCall> toolCalls, String toolCallId) {

		public Message(String role, String content) {
			this(role, content, List.of(), null);
		}

		public static Message asking(Reply reply) {
			return new Message("assistant", reply.content(), reply.toolCalls(), null);
		}

		public static Message result(String toolCallId, String content) {
			return new Message("tool", content, List.of(), toolCallId);
		}

	}

	/** Whether the model may ask for a tool. It is never forced to, so there is no third value. */
	enum ToolChoice {

		AUTO, NONE

	}

	/** Why the model stopped writing. */
	enum StopReason {

		STOP, TOOL_CALLS, LENGTH, CONTENT_FILTER, ERROR, UNKNOWN

	}

	/**
	 * @param name name of the prompt; it chooses the model
	 * @param schema form of the answer, or null when any text is allowed
	 * @param tools also sent when {@code toolChoice} is {@code NONE}, because the messages before can use them
	 * @param maxOutputTokens longest answer, or 0 for the default
	 */
	record Request(List<Message> messages, String name, JsonNode schema, List<Tool> tools, ToolChoice toolChoice,
			int maxOutputTokens) {

		public Request {
			messages = List.copyOf(messages);
			tools = List.copyOf(tools);
		}

		Request with(List<Message> other) {
			return new Request(other, name, schema, tools, toolChoice, maxOutputTokens);
		}

	}

	/** {@code costUsd} is null when the provider does not report it. */
	record Reply(String content, String modelId, int inputTokens, int outputTokens, BigDecimal costUsd,
			StopReason stopReason, List<ToolCall> toolCalls) {

		/** A finished answer that asks for no tool. */
		public Reply(String content, String modelId, int inputTokens, int outputTokens, BigDecimal costUsd) {
			this(content, modelId, inputTokens, outputTokens, costUsd, StopReason.STOP, List.of());
		}

	}

	/** Makes one attempt without tools; only {@link BudgetedCall} repeats it. */
	Reply complete(List<Message> messages, String schemaName, JsonNode schema);

	/** Makes one attempt; only {@link BudgetedCall} repeats it. */
	default Reply complete(Request request) {
		if (!request.tools().isEmpty()) {
			throw new UnsupportedOperationException("This client cannot use tools");
		}
		return complete(request.messages(), request.name(), request.schema());
	}

	/** The most time that one attempt can take. */
	default Duration longestAttempt() {
		return Duration.ZERO;
	}

	/** The longest answer when a request sets none. */
	default int maxOutputTokens() {
		return 0;
	}

	/** The model that is asked for this schema. A reply names the one that answered. */
	default String modelId(String schemaName) {
		return "unknown";
	}

}
