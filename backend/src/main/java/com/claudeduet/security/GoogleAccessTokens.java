package com.claudeduet.security;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.persistence.OAuthCredential.Status;
import com.claudeduet.security.GoogleAccessException.Reason;
import com.claudeduet.security.GoogleTokenClient.AccessToken;
import org.springframework.stereotype.Component;

/** Short-lived Google access tokens, kept in memory only. */
@Component
public class GoogleAccessTokens {

	private static final Duration MARGIN = Duration.ofMinutes(1);

	/** {@code connectionVersion} ties the token to one sign-in, so an older token is never reused. */
	private record Cached(UUID userId, Instant connectionVersion, AccessToken token) {
	}

	private final GoogleConnectionService connections;

	private final GoogleTokenClient tokenClient;

	private Cached cached;

	public GoogleAccessTokens(GoogleConnectionService connections, GoogleTokenClient tokenClient) {
		this.connections = connections;
		this.tokenClient = tokenClient;
	}

	/** Returns a valid access token, or fails with a {@link GoogleAccessException}. */
	public synchronized String forUser(UUID userId) {
		OAuthCredential connection = activeConnection(userId);
		if (cached == null || !cached.userId().equals(userId)
				|| !cached.connectionVersion().equals(connection.getUpdatedAt())
				|| cached.token().expiresAt().isBefore(Instant.now().plus(MARGIN))) {
			cached = null;
			AccessToken token = refresh(connection);
			activeConnection(userId); // the user may have disconnected meanwhile
			cached = new Cached(userId, connection.getUpdatedAt(), token);
		}
		return cached.token().value();
	}

	private OAuthCredential activeConnection(UUID userId) {
		return connections.find(userId)
			.filter((connection) -> connection.getStatus() == Status.ACTIVE)
			.orElseThrow(() -> {
				cached = null;
				return new GoogleAccessException(Reason.REAUTH_REQUIRED, "Sign in with Google again");
			});
	}

	private AccessToken refresh(OAuthCredential connection) {
		try {
			return tokenClient.refresh(connections.refreshToken(connection)
				.orElseThrow(() -> new GoogleAccessException(Reason.REAUTH_REQUIRED, "Sign in with Google again")));
		}
		catch (GoogleAccessException ex) {
			if (ex.getReason() == Reason.REAUTH_REQUIRED) {
				connections.requireReauth(connection.getUserId(), connection.getUpdatedAt());
			}
			throw ex;
		}
	}

}
