package com.claudeduet.api;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import com.claudeduet.watch.EmailWatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class DisconnectTests extends IntegrationTest {

	@Autowired
	private EmailWatch watch;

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

	@ParameterizedTest
	@ValueSource(ints = { 1, 2 })
	void theEmailWatchKeepsNothingAlsoWhenACheckIsRunning(int stopAtRead) {
		UUID anna = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		watch.check(anna, Instant.now().minus(Duration.ofHours(1)), true, false);
		google.addMessage("m1", "Lan Tran <lan@example.com>", "Plan", Instant.now().minus(Duration.ofMinutes(5)), "The plan is ready.");
		AtomicInteger reads = new AtomicInteger();
		google.duringRead = () -> {
			if (reads.incrementAndGet() == stopAtRead) {
				browser.sendWithCsrf("DELETE", "/api/connection");
			}
		};

		watch.check(anna, Instant.now(), false, true);

		assertThat(reads.get()).isGreaterThanOrEqualTo(stopAtRead);
		assertThat(count("oauth_credential")).isZero();
		assertThat(count("email_watch")).isZero();
		assertThat(count("email_triage")).isZero();
		assertThat(count("email")).isZero();
		assertThat(count("conversation")).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM run WHERE status IS NULL", Integer.class)).isZero();
	}

	@Test
	void anotherAccountCanConnectAfterwards() {
		browser.sendWithCsrf("DELETE", "/api/connection");

		browser.signIn(FakeGoogle.BEN);

		assertThat(browser.connection().path("email").asString()).isEqualTo("ben@example.com");
	}

}
