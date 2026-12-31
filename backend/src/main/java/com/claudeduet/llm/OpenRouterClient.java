package com.claudeduet.llm;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.claudeduet.common.Backoff;
import com.claudeduet.llm.ModelException.Reason;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Calls OpenRouter and asks for output that follows a JSON schema. The settings choose the model for each prompt. A
 * failed call is never sent to another model. A model that keeps failing is left alone for a while.
 */
@Component
public class OpenRouterClient implements ModelClient {

	/**
	 * Prompts that never hold text from the user's mailbox or calendar: the choice of a Skill, and two that only the
	 * evaluation uses with made-up emails. Every other prompt goes only to a provider that keeps nothing, so a new one is
	 * private until it is listed here.
	 */
	private static final Set<String> NOT_PRIVATE = Set.of("skill_selection", "email_analysis", "evidence_answer");

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

	private final String apiKey;

	private final String defaultModel;

	private final String routingModel;

	private final String emailModel;

	private final String agentModel;

	private final int maxOutputTokens;

	private final Duration longestAttempt;

	private final int pauseAfter;

	private final Duration pause;

	private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

	private final RestClient http;

	public OpenRouterClient(@Value("${app.llm.base-url}") String baseUrl, @Value("${app.llm.api-key}") String apiKey,
			@Value("${app.llm.model}") String defaultModel, @Value("${app.llm.routing-model}") String routingModel,
			@Value("${app.llm.email-model}") String emailModel, @Value("${app.llm.agent-model}") String agentModel,
			@Value("${app.llm.max-output-tokens}") int maxOutputTokens,
			@Value("${app.llm.read-timeout}") Duration readTimeout,
			@Value("${app.llm.pause-after}") int pauseAfter, @Value("${app.llm.pause}") Duration pause) {
		this.apiKey = apiKey.strip();
		this.defaultModel = defaultModel.strip();
		this.routingModel = routingModel.strip();
		this.emailModel = emailModel.strip();
		this.agentModel = agentModel.strip();
		this.maxOutputTokens = maxOutputTokens;
		this.longestAttempt = CONNECT_TIMEOUT.plus(readTimeout);
		this.pauseAfter = pauseAfter;
		this.pause = pause;
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
		requestFactory.setReadTimeout(readTimeout);
		this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
	}

	/** For programs that make many calls, so that they stop before the first one. */
	public void requireConfigured() {
		requireConfigured(defaultModel);
	}

	private void requireConfigured(String model) {
		if (apiKey.isEmpty() || model.isEmpty()) {
			throw new ModelException(Reason.NOT_CONFIGURED, "OPENROUTER_API_KEY and OPENROUTER_MODEL must both be set");
		}
	}

	@Override
	public Duration longestAttempt() {
		return longestAttempt;
	}

	@Override
	public int maxOutputTokens() {
		return maxOutputTokens;
	}

	@Override
	public String modelId(String schemaName) {
		String own = switch (schemaName) {
			case "request_analysis", "skill_selection", "lookup_arguments", "lookup_answer", "review_scope",
					"reply_writing", "email_writing", "meeting_reading", "own_event_reading" -> routingModel;
			case "email_analysis" -> emailModel;
			case "agent_plan", "agent_step", "agent_summary", "agent_answer", "email_ranking", "brief_writing", "hourly_update", "worker_step",
					"worker_findings", "review_pairs" -> agentModel;
			default -> "";
		};
		return own.isEmpty() ? defaultModel : own;
	}

	@Override
	public Reply complete(List<Message> messages, String schemaName, JsonNode schema) {
		return complete(new Request(messages, schemaName, schema, List.of(), ToolChoice.NONE, 0));
	}

	@Override
	public Reply complete(Request request) {
		String model = modelId(request.name());
		requireConfigured(model);
		CircuitBreaker breaker = breakers.computeIfAbsent(model,
				name -> new CircuitBreaker(pauseAfter, pause, Clock.systemUTC()));
		if (!breaker.allowsCall()) {
			throw new ModelException(Reason.CIRCUIT_OPEN,
					"The model failed several times in a row and is paused. Please try again in a minute");
		}
		// Any answer that is not a temporary failure shows that the model can be reached.
		boolean working = false;
		try {
			Reply reply = send(model, request);
			working = true;
			return reply;
		}
		catch (ModelException ex) {
			working = !ex.isTemporary();
			throw ex;
		}
		finally {
			if (working) {
				breaker.worked();
			}
			else {
				breaker.failed();
			}
		}
	}

	private Map<String, Object> body(String model, Request request) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("model", model);
		body.put("messages", request.messages().stream().map(OpenRouterClient::message).toList());
		body.put("max_tokens", longestAnswer(request));
		if (request.schema() != null) {
			body.put("response_format", Map.of("type", "json_schema", "json_schema",
					Map.of("name", request.name(), "strict", true, "schema", request.schema())));
		}
		if (!request.tools().isEmpty()) {
			body.put("tools", request.tools()
				.stream()
				.map(tool -> Map.of("type", "function", "function", Map.of("name", tool.name(), "description",
						tool.description(), "strict", true, "parameters", tool.parameters())))
				.toList());
			body.put("tool_choice", request.toolChoice().name().toLowerCase(Locale.ROOT));
			body.put("parallel_tool_calls", true);
		}
		// Only use providers that really support the schema and the tools.
		body.put("provider", NOT_PRIVATE.contains(request.name()) ? Map.of("require_parameters", true)
				: Map.of("require_parameters", true, "zdr", true, "data_collection", "deny"));
		return body;
	}

	private static Map<String, Object> message(Message message) {
		Map<String, Object> form = new LinkedHashMap<>();
		form.put("role", message.role());
		form.put("content", message.content());
		if (!message.toolCalls().isEmpty()) {
			form.put("tool_calls", message.toolCalls()
				.stream()
				.map(call -> Map.of("id", call.id(), "type", "function", "function",
						Map.of("name", call.name(), "arguments", call.arguments())))
				.toList());
		}
		if (message.toolCallId() != null) {
			form.put("tool_call_id", message.toolCallId());
		}
		return form;
	}

	private int longestAnswer(Request request) {
		return (request.maxOutputTokens() > 0) ? request.maxOutputTokens() : maxOutputTokens;
	}

	private Reply send(String model, Request request) {
		JsonNode response;
		try {
			response = http.post()
				.uri("/chat/completions")
				.headers(headers -> headers.setBearerAuth(apiKey))
				.contentType(MediaType.APPLICATION_JSON)
				.body(body(model, request))
				.retrieve()
				.body(JsonNode.class);
		}
		catch (RestClientResponseException ex) {
			HttpHeaders headers = ex.getResponseHeaders();
			String retryAfter = (headers != null) ? headers.getFirst(HttpHeaders.RETRY_AFTER) : null;
			if (ex.getStatusCode().value() == 404 && !NOT_PRIVATE.contains(request.name())) {
				throw new ModelException(Reason.REJECTED,
						"No provider of this model promises to keep no data, so your emails and events were not sent (404)");
			}
			throw failure(ex.getStatusCode().value(), Backoff.retryAfter(retryAfter));
		}
		catch (RestClientException ex) {
			throw new ModelException(Reason.UNAVAILABLE, "The model did not answer in time or could not be reached");
		}
		return read(response, model, request);
	}

	private Reply read(JsonNode response, String model, Request request) {
		if (response == null) {
			throw new ModelException(Reason.UNAVAILABLE, "The model returned an empty response");
		}
		JsonNode choice = response.path("choices").path(0);
		// OpenRouter can report a provider error inside a 200 response.
		for (JsonNode error : List.of(response.path("error"), choice.path("error"))) {
			if (error.isObject()) {
				throw failure(error.path("code").asInt(0), null);
			}
		}
		JsonNode usage = response.path("usage");
		BigDecimal cost = usage.path("cost").isNumber() ? usage.path("cost").decimalValue() : null;
		StopReason stopReason = stopReason(choice.path("finish_reason").asString(""));
		// An unusable answer costs tokens too, so the failure reports them. Its text is left out.
		Reply unusable = new Reply("", response.path("model").asString(model), usage.path("prompt_tokens").asInt(0),
				usage.path("completion_tokens").asInt(0), cost, stopReason, List.of());
		JsonNode message = choice.path("message");
		if (!message.path("refusal").asString("").isEmpty()) {
			throw new ModelException(Reason.REFUSED, "The model refused to answer", unusable);
		}
		switch (stopReason) {
			case STOP, TOOL_CALLS -> {
			}
			case LENGTH -> throw new ModelException(Reason.CUT_OFF,
					"The answer was cut off at " + longestAnswer(request) + " tokens", unusable);
			case CONTENT_FILTER -> throw new ModelException(Reason.REFUSED, "The model refused to answer", unusable);
			case ERROR -> throw new ModelException(Reason.UNAVAILABLE, "The model broke off with an error", unusable);
			case UNKNOWN -> throw new ModelException(Reason.UNKNOWN_STOP,
					"The model stopped for a reason that this program does not know", unusable);
		}
		String content = message.path("content").asString("");
		List<ToolCall> toolCalls = (stopReason == StopReason.TOOL_CALLS) ? toolCalls(message) : List.of();
		boolean mayBeEmpty = request.toolChoice() == ToolChoice.AUTO && stopReason == StopReason.STOP;
		if (content.isBlank() && toolCalls.isEmpty() && !mayBeEmpty) {
			throw new ModelException(Reason.UNAVAILABLE, "The model returned no text", unusable);
		}
		return new Reply(content, unusable.modelId(), unusable.inputTokens(), unusable.outputTokens(), cost, stopReason,
				toolCalls);
	}

	private static List<ToolCall> toolCalls(JsonNode message) {
		return message.path("tool_calls")
			.valueStream()
			.map(call -> new ToolCall(call.path("id").asString(""), call.at("/function/name").asString(""),
					call.at("/function/arguments").asString("")))
			.toList();
	}

	private static StopReason stopReason(String name) {
		return switch (name) {
			case "stop" -> StopReason.STOP;
			case "tool_calls" -> StopReason.TOOL_CALLS;
			case "length" -> StopReason.LENGTH;
			case "content_filter" -> StopReason.CONTENT_FILTER;
			case "error" -> StopReason.ERROR;
			default -> StopReason.UNKNOWN;
		};
	}

	/** Describes a failure by its status only, because an error body can repeat the prompt. */
	private static ModelException failure(int status, Duration retryAfter) {
		return switch (status) {
			case 401, 403 -> new ModelException(Reason.REJECTED, "OpenRouter did not accept the API key (" + status + ")");
			case 402 -> new ModelException(Reason.REJECTED, "The OpenRouter account has no credit left (402)");
			case 404 -> new ModelException(Reason.REJECTED,
					"The model does not exist or no provider supports structured outputs for it (404)");
			case 408 -> new ModelException(Reason.UNAVAILABLE, "The model did not answer in time (408)", null, retryAfter);
			case 429 -> new ModelException(Reason.RATE_LIMITED, "Too many requests to the model (429)", null, retryAfter);
			default -> (status >= 400 && status < 500)
					? new ModelException(Reason.REJECTED, "OpenRouter rejected the request (" + status + ")")
					: new ModelException(Reason.UNAVAILABLE, "The model is not available (" + status + ")", null, retryAfter);
		};
	}

}
