package com.claudeduet.api;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DisconnectTests extends IntegrationTest {

	private TestBrowser otherBrowser;

	@BeforeEach
	void signInTwice() {
		browser.signIn(FakeGoogle.ANNA);
		otherBrowser = new TestBrowser(port, google);
		otherBrowser.signIn(FakeGoogle.ANNA);
	}

	@Test
	void deletesKeysEndsAllSessionsAndRevokes() {
		jdbc.update("""
				INSERT INTO run (id, user_id, request, started_at)
				SELECT gen_random_uuid(), id, 'Prepare my brief', now() FROM app_user""");
		String oldCookie = browser.cookie;

		var response = browser.sendWithCsrf("DELETE", "/api/connection");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).isEqualTo("{\"googleRevoked\":true}");
		assertThat(google.revokedTokens).containsExactly("refresh-subject-anna");
		assertThat(count("oauth_credential")).isZero();
		assertThat(count("spring_session")).isZero();
		assertThat(count("run")).isOne();
		browser.cookie = oldCookie;
		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(otherBrowser.connection().path("signedIn").asBoolean()).isFalse();
	}

	@Test
	void keysAreDeletedEvenWhenGoogleFails() {
		google.revokeStatus = 503;

		var response = browser.sendWithCsrf("DELETE", "/api/connection");

		assertThat(response.body()).isEqualTo("{\"googleRevoked\":false}");
		assertThat(count("oauth_credential")).isZero();
		assertThat(count("spring_session")).isZero();
	}

	@Test
	void anotherAccountCanConnectAfterwards() {
		browser.sendWithCsrf("DELETE", "/api/connection");

		browser.signIn(FakeGoogle.BEN);

		assertThat(browser.connection().path("email").asString()).isEqualTo("ben@example.com");
	}

}
