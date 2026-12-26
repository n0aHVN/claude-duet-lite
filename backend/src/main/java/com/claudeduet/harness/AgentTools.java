package com.claudeduet.harness;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.mcp.McpToolClient;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolPolicy;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The tools as the model sees them. Strict mode wants every argument, so an optional one becomes a required one that may
 * be null. The values are not checked here; {@link ToolDefinitions.Definition#check} does that.
 */
@Component
public class AgentTools {

	/** The model names an email by the label that it got. */
	static final String MESSAGE_ID = "message_id";

	/** The agent has to choose the period, because without one a search silently covers only the last days. */
	private static final String FROM = "from";

	/** Limits that not every provider accepts in strict mode. The descriptions name them, and the tool checks them. */
	private static final Set<String> NOT_STRICT = Set.of("default", "format", "pattern", "minLength", "maxLength",
			"minimum", "maximum");

	private final McpToolClient server;

	private final ToolPolicy policy;

	public AgentTools(McpToolClient server, ToolPolicy policy) {
		this.server = server;
		this.policy = policy;
	}

	/** @throws ConnectorException when the MCP server does not answer */
	public List<Tool> list() {
		return server.tools()
			.stream()
			.filter(tool -> policy.find(tool.name()).isPresent())
			.map(tool -> new Tool(tool.name(), tool.description() + " Use null for an argument that you do not need.",
					strict(tool.name(), JsonMapper.shared().valueToTree(tool.inputSchema()))))
			.toList();
	}

	private static JsonNode strict(String tool, JsonNode schema) {
		List<String> required = schema.path("required").valueStream().map(JsonNode::asString).toList();
		ObjectNode result = JsonMapper.shared().createObjectNode();
		result.put("type", "object");
		result.put("additionalProperties", false);
		ArrayNode all = result.putArray("required");
		ObjectNode properties = result.putObject("properties");
		schema.path("properties").propertyStream().forEach(property -> {
			all.add(property.getKey());
			ObjectNode argument = ((ObjectNode) property.getValue()).deepCopy();
			argument.remove(NOT_STRICT);
			if (property.getKey().equals(MESSAGE_ID)) {
				argument.put("description", "Label of the email to open, such as S1.");
			}
			if (property.getKey().equals(FROM) && tool.equals(ToolDefinitions.GMAIL_SEARCH)) {
				argument.put("description", "Earliest time, ISO 8601 with an offset, such as 2026-12-24T08:00:00+07:00."
						+ " When the request names no period, take the time one year ago.");
			}
			if (!required.contains(property.getKey()) && !property.getKey().equals(FROM)) {
				String type = argument.path("type").asString();
				argument.putArray("type").add(type).add("null");
				if (argument.path("enum") instanceof ArrayNode values) {
					values.addNull();
				}
			}
			properties.set(property.getKey(), argument);
		});
		return result;
	}

	/**
	 * The arguments that the model wrote, without those that are null.
	 * @throws ConnectorException when they are not a JSON object
	 */
	static Map<String, Object> arguments(String json) {
		Map<String, Object> given;
		try {
			given = JsonMapper.shared().readValue(json.isBlank() ? "{}" : json, new TypeReference<LinkedHashMap<String, Object>>() {
			});
		}
		catch (JacksonException ex) {
			given = null;
		}
		if (given == null) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, null, "The arguments are not a JSON object");
		}
		for (String name : new ArrayList<>(given.keySet())) {
			// Some models write the word or an empty text instead of the value
			if (given.get(name) == null || "null".equals(given.get(name)) || "".equals(given.get(name))) {
				given.remove(name);
			}
		}
		return given;
	}

}
