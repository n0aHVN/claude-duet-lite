package com.claudeduet.connectors;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.persistence.OAuthCredential.Status;
import com.claudeduet.security.GoogleAccessException;
import com.claudeduet.security.GoogleAccessException.Reason;
import com.claudeduet.security.GoogleAccessTokens;
import com.claudeduet.security.GoogleConnectionService;
import com.google.api.client.googleapis.services.AbstractGoogleClientRequest;
import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpResponseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every read from Google goes through here: it checks the connection and its permission, limits the time, and is the
 * only place that retries. One read may need several requests; the limits hold for all of them together.
 */
@Component
public class GoogleCalls {

	private static final int MAX_RETRIES = 2;

	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

	private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

	/** Google also uses 403 for "too fast", which is temporary, unlike a missing permission. */
	private static final Set<String> RATE_LIMITS = Set.of("rateLimitExceeded", "userRateLimitExceeded");

	private final GoogleAccessTokens tokens;

	private final GoogleConnectionService connections;

	private final Duration limit;

	private final Duration retryDelay;

	public GoogleCalls(GoogleAccessTokens tokens, GoogleConnectionService connections,
			@Value("${app.google.read-limit}") Duration limit, @Value("${app.google.retry-delay}") Duration retryDelay) {
		this.tokens = tokens;
		this.connections = connections;
		this.limit = limit;
		this.retryDelay = retryDelay;
	}

	/**
	 * Runs one read. The result is discarded when the user disconnected meanwhile.
	 * @param scope the permission that Google must have granted
	 */
	public <T> T read(UUID userId, SourceType source, String scope, Function<Session, T> reader) {
		Instant connectedAt = connection(userId, source, scope).getConnectedAt();
		T result = reader.apply(new Session(userId, source));
		if (!connection(userId, source, scope).getConnectedAt().equals(connectedAt)) {
			throw notAllowed(source);
		}
		return result;
	}

	private OAuthCredential connection(UUID userId, SourceType source, String scope) {
		return connections.find(userId)
			.filter(connection -> connection.getStatus() == Status.ACTIVE)
			.filter(connection -> connection.getGrantedScopes().contains(scope))
			.orElseThrow(() -> notAllowed(source));
	}

	private static ConnectorException notAllowed(SourceType source) {
		return new ConnectorException(Code.PERMISSION_DENIED, source,
				source.label() + " may not be read. Sign in with Google again and allow the access");
	}

	/** The requests of one read. */
	public final class Session {

		private final UUID userId;

		private final SourceType source;

		private final Instant deadline = Instant.now().plus(limit);

		private int retries;

		private Session(UUID userId, SourceType source) {
			this.userId = userId;
			this.source = source;
		}

		/** Sends a request that only reads, because it may be sent again. */
		public <R> R send(AbstractGoogleClientRequest<R> request) {
			while (true) {
				Duration wait = null;
				try {
					return execute(request);
				}
				catch (GoogleAccessException ex) {
					if (ex.getReason() == Reason.REAUTH_REQUIRED) {
						throw notAllowed(source);
					}
				}
				catch (HttpResponseException ex) {
					if (!temporary(ex)) {
						throw permanent(ex.getStatusCode());
					}
					wait = retryAfter(ex.getHeaders().getRetryAfter());
				}
				catch (IOException ex) {
					// Time limit or connection problem: try again
				}
				pause(wait);
			}
		}

		private <R> R execute(AbstractGoogleClientRequest<R> request) throws IOException {
			String token = tokens.forUser(userId);
			HttpRequest http = request.buildHttpRequest();
			http.getHeaders().setAuthorization("Bearer " + token);
			http.setLoggingEnabled(false);
			http.setConnectTimeout(timeout(CONNECT_TIMEOUT));
			http.setReadTimeout(timeout(READ_TIMEOUT));
			return http.execute().parseAs(request.getResponseClass());
		}

		private int timeout(Duration most) {
			Duration left = Duration.between(Instant.now(), deadline);
			if (!left.isPositive()) {
				throw unavailable();
			}
			// 0 would mean no limit
			return (int) Math.max(1, Math.min(most.toMillis(), left.toMillis()));
		}

		private void pause(Duration wanted) {
			if (retries == MAX_RETRIES) {
				throw unavailable();
			}
			long delay = retryDelay.toMillis() << retries++;
			Duration wait = (wanted != null) ? wanted
					: Duration.ofMillis(delay + ThreadLocalRandom.current().nextLong(delay / 2 + 1));
			if (Instant.now().plus(wait).isAfter(deadline)) {
				throw unavailable();
			}
			try {
				Thread.sleep(wait);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw unavailable();
			}
		}

		private ConnectorException permanent(int status) {
			return switch (status) {
				case 401, 403 -> notAllowed(source);
				case 404 -> new ConnectorException(Code.NOT_FOUND, source, source.label() + " has no such entry");
				default -> new ConnectorException(Code.INVALID_ARGUMENTS, source,
						source.label() + " did not accept the request (" + status + ")");
			};
		}

		private ConnectorException unavailable() {
			return new ConnectorException(Code.CONNECTOR_UNAVAILABLE, source,
					source.label() + " did not answer. Try again later");
		}

	}

	private static boolean temporary(HttpResponseException ex) {
		int status = ex.getStatusCode();
		return status == 408 || status == 429 || status >= 500 || (status == 403 && rateLimited(ex.getContent()));
	}

	/** Google's library may remove the outer object of an error, so this looks for the reason at any depth. */
	private static boolean rateLimited(String body) {
		try {
			List<JsonNode> reasons = JsonMapper.shared().readTree((body != null) ? body : "").findValues("reason");
			return reasons.stream().anyMatch(reason -> RATE_LIMITS.contains(reason.asString("")));
		}
		catch (JacksonException ex) {
			return false;
		}
	}

	/** Seconds or a date; null when there is no usable value. */
	private static Duration retryAfter(String value) {
		if (value == null) {
			return null;
		}
		try {
			Duration wait = value.matches("\\d{1,6}") ? Duration.ofSeconds(Long.parseLong(value)) : Duration
				.between(Instant.now(), ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
			return wait.isNegative() ? Duration.ZERO : wait;
		}
		catch (DateTimeParseException ex) {
			return null;
		}
	}

}
