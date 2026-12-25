package com.claudeduet.llm;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.claudeduet.llm.ModelException.Reason;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Calls OpenRouter and asks for output that follows a JSON schema. The settings choose the model for each prompt. A
 * failed call is never sent to another model.
 */
@Component
public class OpenRouterClient implements ModelClient {

	private final String apiKey;

	private final String defaultModel;

	private final String routingModel;

	private final String emailModel;

	private final int maxOutputTokens;

	private final RestClient http;

	public OpenRouterClient(@Value("${app.llm.base-url}") String baseUrl, @Value("${app.llm.api-key}") String apiKey,
			@Value("${app.llm.model}") String defaultModel, @Value("${app.llm.routing-model}") String routingModel,
			@Value("${app.llm.email-model}") String emailModel,
			@Value("${app.llm.max-output-tokens}") int maxOutputTokens,
			@Value("${app.llm.read-timeout}") Duration readTimeout) {
		this.apiKey = apiKey.strip();
		this.defaultModel = defaultModel.strip();
		this.routingModel = routingModel.strip();
		this.emailModel = emailModel.strip();
		this.maxOutputTokens = maxOutputTokens;
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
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
	public String modelId(String schemaName) {
		String own = switch (schemaName) {
			case "request_analysis", "skill_selection" -> routingModel;
			case "email_analysis" -> emailModel;
			default -> "";
		};
		return own.isEmpty() ? defaultModel : own;
	}

	@Override
	public Reply complete(List<Message> messages, String schemaName, JsonNode schema) {
		String model = modelId(schemaName);
		requireConfigured(model);
		Map<String, Object> request = Map.of("model", model, "messages", messages, "max_tokens", maxOutputTokens,
				"response_format",
				Map.of("type", "json_schema", "json_schema",
						Map.of("name", schemaName, "strict", true, "schema", schema)),
				// Only use providers that really support the schema.
				"provider", Map.of("require_parameters", true));
		JsonNode response;
		try {
			response = http.post()
				.uri("/chat/completions")
				.headers(headers -> headers.setBearerAuth(apiKey))
				.contentType(MediaType.APPLICATION_JSON)
				.body(request)
				.retrieve()
				.body(JsonNode.class);
		}
		catch (RestClientResponseException ex) {
			throw failure(ex.getStatusCode().value());
		}
		catch (RestClientException ex) {
			throw new ModelException(Reason.UNAVAILABLE, "The model did not answer in time or could not be reached");
		}
		return read(response, model);
	}

	private Reply read(JsonNode response, String model) {
		if (response == null) {
			throw new ModelException(Reason.UNAVAILABLE, "The model returned an empty response");
		}
		JsonNode choice = response.path("choices").path(0);
		// OpenRouter can report a provider error inside a 200 response.
		for (JsonNode error : List.of(response.path("error"), choice.path("error"))) {
			if (error.isObject()) {
				throw failure(error.path("code").asInt(0));
			}
		}
		JsonNode usage = response.path("usage");
		BigDecimal cost = usage.path("cost").isNumber() ? usage.path("cost").decimalValue() : null;
		// An unusable answer costs tokens too, so the failure reports them. Its text is left out.
		Reply unusable = new Reply("", response.path("model").asString(model), usage.path("prompt_tokens").asInt(0),
				usage.path("completion_tokens").asInt(0), cost);
		String finishReason = choice.path("finish_reason").asString("");
		JsonNode message = choice.path("message");
		if (finishReason.equals("length")) {
			throw new ModelException(Reason.CUT_OFF, "The answer was cut off at " + maxOutputTokens + " tokens",
					unusable);
		}
		if (finishReason.equals("content_filter") || !message.path("refusal").asString("").isEmpty()) {
			throw new ModelException(Reason.REFUSED, "The model refused to answer", unusable);
		}
		String content = message.path("content").asString("");
		if (content.isBlank()) {
			throw new ModelException(Reason.UNAVAILABLE, "The model returned no text", unusable);
		}
		return new Reply(content, unusable.modelId(), unusable.inputTokens(), unusable.outputTokens(), cost);
	}

	/** Describes a failure by its status only, because an error body can repeat the prompt. */
	private static ModelException failure(int status) {
		return switch (status) {
			case 401, 403 -> new ModelException(Reason.REJECTED, "OpenRouter did not accept the API key (" + status + ")");
			case 402 -> new ModelException(Reason.REJECTED, "The OpenRouter account has no credit left (402)");
			case 404 -> new ModelException(Reason.REJECTED,
					"The model does not exist or no provider supports structured outputs for it (404)");
			case 429 -> new ModelException(Reason.RATE_LIMITED, "Too many requests to the model (429)");
			default -> (status >= 400 && status < 500)
					? new ModelException(Reason.REJECTED, "OpenRouter rejected the request (" + status + ")")
					: new ModelException(Reason.UNAVAILABLE, "The model is not available (" + status + ")");
		};
	}

}
