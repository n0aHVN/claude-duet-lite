package com.claudeduet.mcp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.calendar.FoundEvent;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The answer of one tool call: evidence, or an error that says what went wrong. Both are JSON for the model; the form is
 * in specs/001-connectors-mcp/contracts/mcp-tools.md.
 */
public record ToolResult(boolean error, JsonNode content) {

	public static ToolResult of(ReadResult result) {
		return new ToolResult(false, JsonMapper.shared().valueToTree(result));
	}

	/** A change was made, or was found. {@code id} is what Google calls it, or null when nothing was found. */
	static ToolResult change(String id) {
		return new ToolResult(false,
				JsonMapper.shared().valueToTree((id != null) ? Map.of("status", "OK", "id", id) : Map.of("status", "EMPTY")));
	}

	/** An event was created or moved. */
	static ToolResult done() {
		return new ToolResult(false, JsonMapper.shared().valueToTree(Map.of("status", "OK")));
	}

	/** {@code event} is null when there is no such event. */
	static ToolResult of(FoundEvent event) {
		return new ToolResult(false, JsonMapper.shared()
			.valueToTree((event == null) ? Map.of("status", "EMPTY")
					: Map.of("status", "OK", "version", event.version(), "start", event.start(), "end", event.end(), "all_day",
							event.allDay(), "created_by_user", event.createdByUser(), "guests", event.guests(), "repeated",
							event.repeated())));
	}

	public static ToolResult failure(ConnectorException ex) {
		Map<String, Object> error = new LinkedHashMap<>();
		error.put("code", ex.getCode());
		error.put("message", ex.getMessage());
		error.put("source", ex.getSource());
		error.put("retryable", ex.isRetryable());
		return new ToolResult(true, JsonMapper.shared().valueToTree(error));
	}

	/** A call that was refused by a rule of the agent. {@code message} is for the model and holds no content. */
	public static ToolResult refusal(String code, String message) {
		return new ToolResult(true, JsonMapper.shared().valueToTree(Map.of("code", code, "message", message)));
	}

	/** Null when the call succeeded. */
	public String errorCode() {
		return error ? content.path("code").asString() : null;
	}

	/** As text only: the SDK writes structured content to the log when a tool has no schema for its result. */
	CallToolResult toMcp() {
		return CallToolResult.builder(List.of(TextContent.builder(content.toString()).build())).isError(error).build();
	}

	static ToolResult fromMcp(CallToolResult result) {
		if (result.content().size() != 1 || !(result.content().getFirst() instanceof TextContent text)) {
			throw new IllegalStateException("The tool gave no single text");
		}
		return new ToolResult(Boolean.TRUE.equals(result.isError()), JsonMapper.shared().readTree(text.text()));
	}

	/** Without content, so that a result in a log line reveals nothing. */
	@Override
	public String toString() {
		return "ToolResult[" + (error ? errorCode() : "OK") + "]";
	}

}
