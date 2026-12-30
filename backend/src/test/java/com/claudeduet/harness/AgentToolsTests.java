package com.claudeduet.harness;

import java.util.List;
import java.util.Map;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.mcp.McpToolClient;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.mcp.ToolPolicy;
import com.claudeduet.mcp.ToolPolicy.Caller;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AgentToolsTests {

	private final McpToolClient server = mock(McpToolClient.class);

	private final ToolPolicy policy = new ToolPolicy();

	private List<Tool> list() {
		when(server.tools()).thenReturn(new ToolDefinitions().all().stream().map(Definition::tool).toList());
		return new AgentTools(server, policy).list();
	}

	private JsonNode schema(String tool) {
		return list().stream().filter(entry -> entry.name().equals(tool)).findFirst().orElseThrow().parameters();
	}

	@Test
	void everyToolHasAReasonAndARisk() {
		assertThat(list()).extracting(Tool::name)
			.containsExactly("gmail_search_messages", "gmail_get_message", "calendar_list_events")
			.allSatisfy(name -> {
				assertThat(policy.find(name).orElseThrow().reason()).isNotBlank();
				assertThat(policy.find(name).orElseThrow().risk()).isNotNull();
			});
	}

	@Test
	void noModelSeesTheToolThatSends() {
		list();

		for (Caller caller : List.of(Caller.APP, Caller.EMAIL_WORKER, Caller.CALENDAR_WORKER)) {
			assertThat(new AgentTools(server, policy).list(caller)).extracting(Tool::name)
				.doesNotContain("gmail_send_reply", "gmail_send_new", "gmail_find_sent");
		}
	}

	@Test
	void aToolThatIsNotOnTheListNeverReachesTheModel() {
		when(server.tools()).thenReturn(List.of(
				io.modelcontextprotocol.spec.McpSchema.Tool.builder("gmail_send", Map.of("type", "object")).build()));

		assertThat(new AgentTools(server, policy).list()).isEmpty();
	}

	@Test
	void aWorkerSeesOnlyItsOwnTools() {
		list();
		AgentTools tools = new AgentTools(server, policy);

		assertThat(tools.list(Caller.EMAIL_WORKER)).extracting(Tool::name)
			.containsExactly("gmail_search_messages", "gmail_get_message");
		assertThat(tools.list(Caller.CALENDAR_WORKER)).extracting(Tool::name).containsExactly("calendar_list_events");
		assertThat(tools.list(Caller.EMAIL_WORKER).getFirst().parameters().at("/properties/from/description").asString())
			.contains("period of your task")
			.doesNotContain("one year ago");
	}

	@Test
	void everyArgumentIsRequiredAndAnOptionalOneMayBeNull() {
		JsonNode schema = schema("gmail_search_messages");

		assertThat(schema.path("required").valueStream().map(JsonNode::asString))
			.containsExactlyElementsOf(schema.path("properties").propertyNames());
		assertThat(schema.path("additionalProperties").asBoolean()).isFalse();
		assertThat(schema.at("/properties/sender/type").toString()).isEqualTo("[\"string\",\"null\"]");
		assertThat(schema.at("/properties/mailbox/enum").toString()).isEqualTo("[\"received\",\"sent\",\"all\",null]");
		assertThat(schema.at("/properties/max_results/type").toString()).isEqualTo("[\"integer\",\"null\"]");
		assertThat(schema.toString()).doesNotContain("\"default\"", "\"format\"", "\"maxLength\"", "\"minimum\"");
	}

	@Test
	void theAgentHasToChooseThePeriod() {
		assertThat(schema("gmail_search_messages").at("/properties/from/type").asString()).isEqualTo("string");
		assertThat(schema("calendar_list_events").at("/properties/from/type").asString()).isEqualTo("string");
		assertThat(schema("gmail_search_messages").at("/properties/from/description").asString()).contains("one year ago");
		assertThat(schema("calendar_list_events").at("/properties/from/description").asString()).doesNotContain("one year ago");
		assertThat(schema("gmail_search_messages").at("/properties/to/type").toString()).isEqualTo("[\"string\",\"null\"]");
	}

	@Test
	void anEmailIsNamedByItsLabel() {
		JsonNode argument = schema("gmail_get_message").at("/properties/message_id");

		assertThat(argument.path("type").asString()).isEqualTo("string");
		assertThat(argument.path("description").asString()).contains("Label", "S1");
		assertThat(argument.has("pattern")).isFalse();
	}

	@Test
	void leavesOutWhatIsNull() {
		assertThat(AgentTools.arguments("{\"sender\":\"Lan\",\"keywords\":null,\"to\":\"null\",\"mailbox\":\"\",\"max_results\":5}"))
			.isEqualTo(Map.of("sender", "Lan", "max_results", 5));
		assertThat(AgentTools.arguments("")).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "secret", "[1]", "null", "{\"sender\":" })
	void refusesWhatIsNoObjectWithoutRepeatingIt(String json) {
		assertThatExceptionOfType(ConnectorException.class).isThrownBy(() -> AgentTools.arguments(json))
			.withMessage("The arguments are not a JSON object");
	}

}
