package com.claudeduet.mcp;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.calendar.CalendarConnector;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.connectors.calendar.NewEvent;
import com.claudeduet.connectors.gmail.GmailConnector;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.connectors.gmail.GmailQuery.Mailbox;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.security.McpSecret;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.ServerCapabilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The MCP server inside the backend (ADR 0007). {@code SecurityConfig} lets in only requests with {@link McpSecret}, so
 * the user that a request names can be trusted.
 */
@Configuration(proxyBeanMethods = false)
public class McpServerConfig {

	/** Key in {@code _meta} for the user. Never an argument, because a model writes the arguments. */
	static final String USER = "com.claudeduet/user-id";

	private static final int MAX_REQUEST_BYTES = 64 * 1024;

	private static final int DEFAULT_RESULTS = 10;

	private static final Logger log = LoggerFactory.getLogger(McpServerConfig.class);

	/** Runs a tool for a user. The arguments have been checked. */
	private interface Runner extends BiFunction<UUID, Map<String, Object>, ToolResult> {

	}

	@Bean
	HttpServletStatelessServerTransport mcpTransport() {
		return HttpServletStatelessServerTransport.builder()
			.messageEndpoint(McpSecret.PATH)
			.maxRequestSize(MAX_REQUEST_BYTES)
			.build();
	}

	@Bean
	ServletRegistrationBean<HttpServletStatelessServerTransport> mcpServlet(
			HttpServletStatelessServerTransport transport) {
		return new ServletRegistrationBean<>(transport, McpSecret.PATH);
	}

	/**
	 * The SDK's own check of arguments is off, because its messages do not follow our contract and are written to the log.
	 * {@link Definition#check} does the same work.
	 */
	@Bean(destroyMethod = "close")
	McpStatelessSyncServer mcpServer(HttpServletStatelessServerTransport transport, ToolDefinitions definitions,
			GmailConnector gmail, CalendarConnector calendar) {
		Map<String, Runner> runners = Map.of(ToolDefinitions.GMAIL_SEARCH,
				(user, arguments) -> ToolResult.of(gmail.search(user,
						GmailQuery.of((String) arguments.get("keywords"), (String) arguments.get("sender"),
								Mailbox.of((String) arguments.get("mailbox")),
								time(arguments, "from"), time(arguments, "to"),
								Boolean.TRUE.equals(arguments.get("unread_only")), Instant.now()),
						maxResults(arguments))),
				ToolDefinitions.GMAIL_GET,
				(user, arguments) -> ToolResult.of(gmail.get(user, (String) arguments.get("message_id"))),
				ToolDefinitions.CALENDAR_LIST,
				(user, arguments) -> ToolResult.of(calendar.list(user,
						CalendarRange.of(time(arguments, "from"), time(arguments, "to"), Instant.now()),
						maxResults(arguments))),
				ToolDefinitions.GMAIL_SEND_REPLY,
				(user, arguments) -> ToolResult.change(gmail.sendReply(user, (String) arguments.get("message_id"),
						(String) arguments.get("thread_id"), (String) arguments.get("to"), (String) arguments.get("subject"),
						(String) arguments.get("text"), UUID.fromString((String) arguments.get("approval_id")))),
				ToolDefinitions.GMAIL_SEND_NEW,
				(user, arguments) -> ToolResult.change(gmail.sendNew(user, (String) arguments.get("to"),
						(String) arguments.get("subject"), (String) arguments.get("text"),
						UUID.fromString((String) arguments.get("approval_id")))),
				ToolDefinitions.GMAIL_FIND_SENT,
				(user, arguments) -> ToolResult.change(gmail.findSent(user,
						UUID.fromString((String) arguments.get("approval_id")), time(arguments, "since")).orElse(null)),
				ToolDefinitions.CALENDAR_CREATE, (user, arguments) -> {
					calendar.create(user, UUID.fromString((String) arguments.get("approval_id")), position(arguments),
							new NewEvent((String) arguments.get("title"), local(arguments, "start"), local(arguments, "end"),
									(String) arguments.get("location"), (String) arguments.get("description")));
					return ToolResult.done();
				},
				ToolDefinitions.CALENDAR_FIND,
				(user, arguments) -> ToolResult.of(calendar.find(user, (String) arguments.get("event_id")).orElse(null)),
				ToolDefinitions.CALENDAR_MOVE, (user, arguments) -> {
					calendar.move(user, (String) arguments.get("event_id"), (String) arguments.get("version"),
							local(arguments, "start"), local(arguments, "end"));
					return ToolResult.done();
				},
				ToolDefinitions.CALENDAR_SEARCH,
				(user, arguments) -> ToolResult.of(calendar.search(user, (String) arguments.get("keywords"),
						CalendarRange.of(time(arguments, "from"), time(arguments, "to"), Instant.now()), maxResults(arguments))));
		var server = McpServer.sync(transport)
			.serverInfo("claude-duet-lite", "1.0.0")
			.capabilities(ServerCapabilities.builder().tools(false).build())
			.validateToolInputs(false)
			.immediateExecution(true);
		for (Definition definition : definitions.all()) {
			Runner runner = runners.get(definition.name());
			server.toolCall(definition.tool(), (context, request) -> call(definition, request, runner).toMcp());
		}
		return server.build();
	}

	private static ToolResult call(Definition definition, CallToolRequest request, Runner runner) {
		try {
			Map<String, Object> arguments = (request.arguments() != null) ? request.arguments() : Map.of();
			definition.check(arguments);
			return runner.apply(user(definition, request), arguments);
		}
		catch (ConnectorException ex) {
			return ToolResult.failure(ex);
		}
		catch (RuntimeException ex) {
			// Only type and place: the message could repeat content
			log.warn("Tool {} failed with {} at {}", definition.name(), ex.getClass().getName(), place(ex));
			return ToolResult.failure(new ConnectorException(Code.CONNECTOR_UNAVAILABLE, definition.source(),
					"The tool failed. Try again later"));
		}
	}

	/** The first line of our own code. */
	private static String place(RuntimeException ex) {
		return Arrays.stream(ex.getStackTrace())
			.filter(frame -> frame.getClassName().startsWith("com.claudeduet."))
			.findFirst()
			.map(StackTraceElement::toString)
			.orElse("an unknown place");
	}

	private static UUID user(Definition definition, CallToolRequest request) {
		try {
			return UUID.fromString(String.valueOf((request.meta() != null) ? request.meta().get(USER) : null));
		}
		catch (IllegalArgumentException ex) {
			throw new ConnectorException(Code.PERMISSION_DENIED, definition.source(), "The call names no user");
		}
	}

	private static Instant time(Map<String, Object> arguments, String name) {
		return (arguments.get(name) instanceof String text) ? OffsetDateTime.parse(text).toInstant() : null;
	}

	private static int position(Map<String, Object> arguments) {
		return ((Number) arguments.get("position")).intValue();
	}

	private static ZonedDateTime local(Map<String, Object> arguments, String name) {
		try {
			return LocalDateTime.parse((String) arguments.get(name)).atZone(ZoneId.of((String) arguments.get("time_zone")));
		}
		catch (DateTimeException ex) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.CALENDAR, name + " or time_zone is not real");
		}
	}

	private static int maxResults(Map<String, Object> arguments) {
		return (arguments.get("max_results") instanceof Number number) ? number.intValue() : DEFAULT_RESULTS;
	}

}
