package com.claudeduet.mcp;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.security.McpSecret;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.Implementation;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Calls our own MCP server. It checks and records nothing, so everything else must use {@link ToolExecutor}. It connects
 * on first use, because the server's port is known only after the start, and it never tries again.
 */
@Component
public class McpToolClient {

	private static final Logger log = LoggerFactory.getLogger(McpToolClient.class);

	private final McpSecret secret;

	private final Environment environment;

	private final Duration timeout;

	private McpSyncClient client;

	private volatile boolean stopping;

	public McpToolClient(McpSecret secret, Environment environment, @Value("${app.mcp.timeout}") Duration timeout) {
		this.secret = secret;
		this.environment = environment;
		this.timeout = timeout;
	}

	/** The tools that the server offers. */
	public List<Tool> tools() {
		return ask(server -> server.listTools().tools());
	}

	ToolResult call(UUID userId, String tool, Map<String, Object> arguments) {
		return ask(server -> ToolResult.fromMcp(server.callTool(CallToolRequest.builder(tool)
			.arguments(arguments)
			.meta(Map.of(McpServerConfig.USER, userId.toString()))
			.build())));
	}

	/** From now on the web server takes no new connections, and the MCP server is behind it. */
	@EventListener(ContextClosedEvent.class)
	void stop() {
		stopping = true;
	}

	/** @throws AppStoppingException when the app cannot read because it is being stopped */
	private <T> T ask(Function<McpSyncClient, T> question) {
		try {
			return question.apply(client());
		}
		catch (RuntimeException ex) {
			if (stopping) {
				throw new AppStoppingException();
			}
			// Only the type: the message could repeat content
			log.warn("The MCP server gave no answer: {}", ex.getClass().getName());
			throw new ConnectorException(Code.CONNECTOR_UNAVAILABLE, null, "The tool did not answer. Try again later");
		}
	}

	private synchronized McpSyncClient client() {
		if (client == null) {
			String url = "http://127.0.0.1:" + environment.getRequiredProperty("local.server.port");
			client = McpClient
				.sync(HttpClientStreamableHttpTransport.builder(url)
					.endpoint(McpSecret.PATH)
					.customizeClient(http -> http.version(HttpClient.Version.HTTP_1_1))
					.httpRequestCustomizer(
							(request, method, address, body, context) -> request.header("Authorization", secret.header()))
					.build())
				.clientInfo(Implementation.builder("claude-duet-lite", "1.0.0").build())
				.requestTimeout(timeout)
				.build();
		}
		return client;
	}

	@PreDestroy
	synchronized void close() {
		if (client != null) {
			client.close();
			client = null;
		}
	}

}
