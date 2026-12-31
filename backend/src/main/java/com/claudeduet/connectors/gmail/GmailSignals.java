package com.claudeduet.connectors.gmail;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.GoogleCalls;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.security.GoogleConnectionService;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.WatchRequest;
import com.google.auth.Retryable;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The signals that Gmail sends when the inbox changes, through Google Cloud Pub/Sub (ADR 0016). A signal only says that
 * something changed. Its content is neither used nor logged. Errors are {@link ConnectorException}s:
 * {@code CONNECTOR_UNAVAILABLE} may pass by itself, every other code means that the setup is wrong.
 */
@Component
public class GmailSignals {

	private static final String SCOPE = "https://www.googleapis.com/auth/pubsub";

	private static final int MOST = 100;

	private final GoogleCalls calls;

	private final Gmail gmail;

	private final String url;

	private final String topic;

	private final String subscription;

	private final String keyFile;

	private final Duration longestWait;

	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

	/** Null until the key file is read. */
	private GoogleCredentials credentials;

	public GmailSignals(GoogleCalls calls, @Value("${app.google.gmail-url}") String gmailUrl,
			@Value("${app.google.pubsub-url}") String url, @Value("${app.watch.topic}") String topic,
			@Value("${app.watch.subscription}") String subscription, @Value("${app.watch.key-file}") String keyFile,
			@Value("${app.watch.longest-wait}") Duration longestWait) {
		this.calls = calls;
		this.gmail = new Gmail.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(), null).setRootUrl(gmailUrl)
			.setApplicationName("claude-duet-lite")
			.build();
		this.url = url;
		this.topic = topic;
		this.subscription = subscription;
		this.keyFile = keyFile;
		this.longestWait = longestWait;
	}

	/** Whether all settings have a value. */
	public boolean isConfigured() {
		return Stream.of(topic, subscription, keyFile).noneMatch(String::isBlank);
	}

	/** Asks Gmail to send its signals for the inbox. Changes no email. Gmail stops after 7 days, so it is repeated daily. */
	public void register(UUID userId) {
		WatchRequest inbox = new WatchRequest().setTopicName(topic).setLabelIds(List.of("INBOX"));
		calls.read(userId, SourceType.GMAIL, GoogleConnectionService.GMAIL_SCOPE, session -> {
			try {
				return session.send(gmail.users().watch("me", inbox));
			}
			catch (IOException ex) {
				throw unavailable();
			}
		});
	}

	/**
	 * Waits until there are signals, takes all of them and confirms them.
	 * @return false when none came for a while
	 */
	public boolean await() {
		List<String> received;
		try {
			received = post("pull", Map.of("maxMessages", MOST)).path("receivedMessages")
				.valueStream()
				.map(signal -> signal.path("ackId").asString(""))
				.filter(id -> !id.isEmpty())
				.toList();
		}
		catch (HttpTimeoutException ex) {
			if (ex instanceof HttpConnectTimeoutException) {
				throw unavailable();
			}
			return false;
		}
		if (received.isEmpty()) {
			return false;
		}
		try {
			post("acknowledge", Map.of("ackIds", received));
		}
		catch (HttpTimeoutException | ConnectorException ex) {
			// They come again and lead to one more check, which does no harm
		}
		return true;
	}

	private JsonNode post(String action, Map<String, Object> body) throws HttpTimeoutException {
		HttpRequest request = HttpRequest.newBuilder(URI.create(url + "v1/" + subscription + ":" + action))
			.timeout(longestWait)
			.header("Authorization", "Bearer " + token())
			.header("Content-Type", "application/json")
			.POST(BodyPublishers.ofString(JsonMapper.shared().writeValueAsString(body)))
			.build();
		try {
			HttpResponse<String> answer = http.send(request, BodyHandlers.ofString());
			int status = answer.statusCode();
			if (status == 200) {
				return JsonMapper.shared().readTree(answer.body());
			}
			if (status == 401) {
				// The next try gets a new token, and says clearly when the key is refused
				forgetToken();
			}
			if (status == 401 || status == 408 || status == 429 || status >= 500) {
				throw unavailable();
			}
			throw wrongSetup("Pub/Sub refused the subscription (" + status + ")");
		}
		catch (HttpTimeoutException ex) {
			throw ex;
		}
		catch (IOException | JacksonException ex) {
			throw unavailable();
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw unavailable();
		}
	}

	private synchronized void forgetToken() {
		credentials = null;
	}

	private synchronized String token() {
		if (credentials == null) {
			try (InputStream key = new FileInputStream(keyFile)) {
				credentials = GoogleCredentials.fromStream(key).createScoped(SCOPE);
			}
			catch (IOException | RuntimeException ex) {
				// Without the cause, because it could hold a part of the file
				throw wrongSetup("The key file of the signals cannot be read");
			}
		}
		try {
			credentials.refreshIfExpired();
			return credentials.getAccessToken().getTokenValue();
		}
		catch (IOException ex) {
			if (ex instanceof Retryable refusal && !refusal.isRetryable()) {
				credentials = null;
				throw wrongSetup("Google refused the key of the signals");
			}
			throw unavailable();
		}
	}

	private static ConnectorException wrongSetup(String message) {
		return new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL, message);
	}

	private static ConnectorException unavailable() {
		return new ConnectorException(Code.CONNECTOR_UNAVAILABLE, SourceType.GMAIL, "Google's signals did not answer");
	}

}
