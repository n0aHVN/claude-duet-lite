package com.claudeduet.connectors;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.claudeduet.common.Backoff;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.security.GoogleAccessException;
import com.claudeduet.security.GoogleAccessException.Reason;
import com.claudeduet.security.GoogleAccessTokens;
import com.claudeduet.security.GoogleConnectionService;
import com.google.api.client.googleapis.services.AbstractGoogleClientRequest;
import com.google.api.client.http.HttpRequest;
import com.google.api.client.http.HttpResponseException;
import com.google.api.client.util.Types;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every call to Google goes through here: it checks the connection and its permission, limits the time, and is the only
 * place that retries. One read may need several requests; the limits hold for all of them together. Only
 * {@link Session#sendOnce} changes something, and it never tries again.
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

	private final Backoff backoff;

	public GoogleCalls(GoogleAccessTokens tokens, GoogleConnectionService connections,
			@Value("${app.google.read-limit}") Duration limit, @Value("${app.google.retry-delay}") Duration retryDelay) {
		this.tokens = tokens;
		this.connections = connections;
		this.limit = limit;
		this.backoff = new Backoff(retryDelay);
	}

	/**
	 * Runs one read. The result is discarded when the user disconnected meanwhile.
	 * @param scope the permission that Google must have granted
	 */
	public <T> T read(UUID userId, SourceType source, String scope, Function<Session, T> reader) {
		Instant connectedAt = connection(userId, source, scope).getConnectedAt();
		T result = reader.apply(new Session(userId, source));
		if (!connection(userId, source, scope).getConnectedAt().equals(connectedAt)) {
			throw ConnectorException.notAllowed(source);
		}
		return result;
	}

	/**
	 * Makes one change. Unlike a read its result counts also when the user disconnected meanwhile, because it happened.
	 * @param scopes the permissions that Google must have granted
	 */
	public <T> T change(UUID userId, SourceType source, Set<String> scopes, Function<Session, T> maker) {
		if (scopes.stream().anyMatch(scope -> connections.findUsable(userId, scope).isEmpty())) {
			throw ConnectorException.changeNotAllowed(source);
		}
		return maker.apply(new Session(userId, source));
	}

	private OAuthCredential connection(UUID userId, SourceType source, String scope) {
		return connections.findUsable(userId, scope).orElseThrow(() -> ConnectorException.notAllowed(source));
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
						throw ConnectorException.notAllowed(source);
					}
				}
				catch (HttpResponseException ex) {
					if (!temporary(ex)) {
						throw permanent(ex.getStatusCode());
					}
					wait = Backoff.retryAfter(ex.getHeaders().getRetryAfter());
				}
				catch (IOException ex) {
					// Time limit or connection problem: try again
				}
				pause(wait);
			}
		}

		/**
		 * Sends a request that changes something, one time. A clear refusal gives its own code. Everything else gives
		 * {@code RESULT_UNKNOWN}, because Google may have done it.
		 */
		public <R> R sendOnce(AbstractGoogleClientRequest<R> request) {
			try {
				return execute(request);
			}
			catch (GoogleAccessException ex) {
				throw (ex.getReason() == Reason.REAUTH_REQUIRED) ? ConnectorException.changeNotAllowed(source) : unavailable();
			}
			catch (HttpResponseException ex) {
				int status = ex.getStatusCode();
				if (status == 401 || status == 403) {
					throw ConnectorException.changeNotAllowed(source);
				}
				// 409: there is an entry with this ID already, so an earlier request may have made it
				if (status != 408 && status != 409 && status < 500) {
					throw permanent(status);
				}
			}
			catch (IOException ex) {
				// Time limit or connection problem
			}
			throw new ConnectorException(Code.RESULT_UNKNOWN, source, source.label() + " did not say whether it was done");
		}

		private <R> R execute(AbstractGoogleClientRequest<R> request) throws IOException {
			String token = tokens.forUser(userId);
			HttpRequest http = request.buildHttpRequest();
			http.getHeaders().setAuthorization("Bearer " + token);
			http.setLoggingEnabled(false);
			http.setConnectTimeout(timeout(CONNECT_TIMEOUT));
			http.setReadTimeout(timeout(READ_TIMEOUT));
			R answer = http.execute().parseAs(request.getResponseClass());
			// Google sends no body when none of the wanted fields has a value, for example when nothing was found
			return (answer != null) ? answer : Types.newInstance(request.getResponseClass());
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
			Duration delay = backoff.delay(retries++);
			Duration wait = (wanted != null) ? wanted : delay;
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
				case 401, 403 -> ConnectorException.notAllowed(source);
				case 404 -> new ConnectorException(Code.NOT_FOUND, source, source.label() + " has no such entry");
				// The request named the version that it wants to change
				case 412 -> new ConnectorException(Code.CHANGED_MEANWHILE, source, "The entry was changed in the meantime");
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

}
