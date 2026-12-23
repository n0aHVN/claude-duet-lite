package com.claudeduet.security;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.claudeduet.BackendApplication;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;

import static org.assertj.core.api.Assertions.assertThat;

class BrowserSessionTests extends IntegrationTest {

	private static final long DAY = Duration.ofDays(1).toMillis();

	@Autowired
	private JdbcConnectionDetails database;

	@Test
	void cookieIsHiddenFromScriptsAndOutlivesTheSession() {
		browser.signIn(FakeGoogle.ANNA);

		assertThat(browser.setCookieHeader).startsWith("SESSION=")
			.contains("HttpOnly", "SameSite=Lax", "Path=/", "Max-Age=34560000");
	}

	@Test
	void signInSurvivesARestart() {
		browser.signIn(FakeGoogle.ANNA);
		List<String> args = new ArrayList<>(List.of("--server.port=0", "--spring.profiles.active=test",
				"--spring.datasource.url=" + database.getJdbcUrl(),
				"--spring.datasource.username=" + database.getUsername(),
				"--spring.datasource.password=" + database.getPassword()));
		google.properties().forEach((name, value) -> args.add("--" + name + "=" + value));

		try (var restarted = new SpringApplicationBuilder(BackendApplication.class).run(args.toArray(String[]::new))) {
			int newPort = restarted.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
			TestBrowser sameBrowser = new TestBrowser(newPort, google);
			sameBrowser.cookie = browser.cookie;

			assertThat(sameBrowser.connection().path("email").asString()).isEqualTo("anna@example.com");
		}
	}

	@Test
	void sevenUnusedDaysEndTheSession() {
		browser.signIn(FakeGoogle.ANNA);
		pretendLastUseWas(7 * DAY + 1000);

		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(count("oauth_credential")).isOne();
	}

	@Test
	void eachUseStartsTheSevenDaysAgain() {
		browser.signIn(FakeGoogle.ANNA);
		pretendLastUseWas(6 * DAY);

		assertThat(browser.connection().path("signedIn").asBoolean()).isTrue();

		long expiry = jdbc.queryForObject("SELECT expiry_time FROM spring_session", Long.class);
		assertThat(expiry - System.currentTimeMillis()).isBetween(7 * DAY - 60_000, 7 * DAY);
	}

	@Test
	void signOutEndsTheSessionButKeepsTheConnection() {
		browser.signIn(FakeGoogle.ANNA);
		String oldCookie = browser.cookie;

		assertThat(browser.sendWithCsrf("POST", "/api/session/sign-out").statusCode()).isEqualTo(204);

		browser.cookie = oldCookie;
		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(count("spring_session")).isZero();
		assertThat(count("oauth_credential")).isOne();
		assertThat(google.revokedTokens).isEmpty();
	}

	@Test
	void changesNeedTheCsrfToken() {
		browser.signIn(FakeGoogle.ANNA);

		assertThat(browser.send("POST", "/api/session/sign-out", null).statusCode()).isEqualTo(403);
		assertThat(browser.send("DELETE", "/api/connection", "wrong").statusCode()).isEqualTo(403);
		assertThat(count("oauth_credential")).isOne();
	}

	@Test
	void everythingElseNeedsASession() {
		var response = browser.get("/api/anything");

		assertThat(response.statusCode()).isEqualTo(401);
		assertThat(response.body()).isEqualTo("{\"code\":\"NOT_SIGNED_IN\"}");
		assertThat(browser.get("/mcp").statusCode()).isEqualTo(401);
		assertThat(browser.get("/api/connection").body()).isEqualTo("{\"signedIn\":false}");
		assertThat(count("spring_session")).isZero();

		assertThat(browser.send("DELETE", "/api/connection", null).statusCode()).isEqualTo(401);
	}

	private void pretendLastUseWas(long millisAgo) {
		jdbc.update("UPDATE spring_session SET last_access_time = last_access_time - ?, expiry_time = expiry_time - ?",
				millisAgo, millisAgo);
	}

}
