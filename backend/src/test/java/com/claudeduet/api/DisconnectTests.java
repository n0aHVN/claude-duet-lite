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
		jdbc.update("""
				INSERT INTO email (id, user_id, gmail_message_id, gmail_thread_id, received_at, encrypted_preview, text_cut,
				first_read_at) SELECT gen_random_uuid(), id, 'm1', 't1', now(), 'x'::bytea, false, now() FROM app_user""");
		jdbc.update("""
				INSERT INTO run_step (run_id, step_key, kind, status, prompt_hash, result, created_at)
				SELECT id, kind, kind, 'DONE', CASE WHEN kind = 'MODEL' THEN 'x' END, '{}', now()
				FROM run, unnest(ARRAY['MODEL', 'READ', 'CHANGE']) kind""");
		String oldCookie = browser.cookie;

		var response = browser.sendWithCsrf("DELETE", "/api/connection");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).isEqualTo("{\"googleRevoked\":true}");
		assertThat(google.revokedTokens).containsExactly("refresh-subject-anna");
		assertThat(count("oauth_credential")).isZero();
		assertThat(count("spring_session")).isZero();
		assertThat(count("email")).isZero();
		assertThat(jdbc.queryForObject("SELECT stop_reason FROM run", String.class)).isEqualTo("INTERRUPTED");
		assertThat(jdbc.queryForList("SELECT kind FROM run_step", String.class)).containsExactly("CHANGE");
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
