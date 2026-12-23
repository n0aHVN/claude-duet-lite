package com.claudeduet.security;

import java.util.UUID;

import com.claudeduet.security.GoogleAccessException.Reason;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class GoogleAccessTokensTests extends IntegrationTest {

	@Autowired
	private GoogleAccessTokens tokens;

	@Autowired
	private GoogleConnectionService connections;

	@Autowired
	private GoogleTokenClient tokenClient;

	private UUID userId;

	@BeforeEach
	void connect() {
		browser.signIn(FakeGoogle.ANNA);
		userId = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
	}

	@Test
	void tokenIsReusedUntilItExpires() {
		String first = tokens.forUser(userId);

		assertThat(tokens.forUser(userId)).isEqualTo(first);
		assertThat(google.refreshCount()).isOne();
	}

	@Test
	void expiringTokenIsReplaced() {
		google.accessTokenSeconds = 30;
		String first = tokens.forUser(userId);

		assertThat(tokens.forUser(userId)).isNotEqualTo(first);
	}

	@Test
	void restartGetsANewTokenFromTheStoredConnection() {
		tokens.forUser(userId);
		GoogleAccessTokens afterRestart = new GoogleAccessTokens(connections, tokenClient);

		assertThat(afterRestart.forUser(userId)).startsWith("access-");
		assertThat(google.refreshCount()).isEqualTo(2);
	}

	@Test
	void refusedRefreshAsksForSignInAndIsNotRetried() {
		google.refreshStatus = 400;
		google.refreshError = "invalid_grant";

		assertFails(Reason.REAUTH_REQUIRED);
		assertFails(Reason.REAUTH_REQUIRED);

		assertThat(google.refreshCount()).isOne();
		assertThat(browser.connection().path("status").asString()).isEqualTo("REAUTH_REQUIRED");
	}

	@Test
	void signingInAgainRestoresAccess() {
		google.refreshStatus = 400;
		google.refreshError = "invalid_grant";
		assertFails(Reason.REAUTH_REQUIRED);
		google.refreshStatus = 200;

		browser.signIn(FakeGoogle.ANNA, FakeGoogle.ALL_SCOPES, "refresh-new");

		assertThat(tokens.forUser(userId)).startsWith("access-");
		assertThat(google.tokenRequests.getLast()).containsEntry("refresh_token", "refresh-new");
	}

	@Test
	void temporaryFailureKeepsTheConnection() {
		google.refreshStatus = 503;

		assertFails(Reason.UNAVAILABLE);

		assertThat(browser.connection().path("status").asString()).isEqualTo("ACTIVE");
	}

	@Test
	void noTokenAfterDisconnect() {
		tokens.forUser(userId);
		connections.disconnect(userId);

		assertFails(Reason.REAUTH_REQUIRED);
	}

	@Test
	void disconnectDuringARefreshDiscardsTheToken() {
		google.duringRefresh = () -> connections.disconnect(userId);

		assertFails(Reason.REAUTH_REQUIRED);
	}

	private void assertFails(Reason reason) {
		assertThatExceptionOfType(GoogleAccessException.class).isThrownBy(() -> tokens.forUser(userId))
			.satisfies((ex) -> assertThat(ex.getReason()).isEqualTo(reason));
	}

}
