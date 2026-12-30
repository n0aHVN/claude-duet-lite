package com.claudeduet.security;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import com.claudeduet.support.TestBrowser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class GoogleSignInTests extends IntegrationTest {

	private static final String HOME = "http://localhost:3000/";

	@Autowired
	private TokenCipher cipher;

	@Test
	void firstSignInAsksForReadOnlyOfflineAccessWithPkceAndConsent() {
		String request = decoded(browser.startSignIn());

		assertThat(request).contains("access_type=offline", "prompt=consent", "code_challenge=",
				"code_challenge_method=S256");
		assertThat(request).contains("scope=openid email profile " + FakeGoogle.GMAIL + " " + FakeGoogle.GMAIL_SEND + " "
				+ FakeGoogle.CALENDAR + " " + FakeGoogle.CALENDAR_WRITE + "&");
	}

	@Test
	void signInConnectsTheAccount() {
		assertThat(browser.signIn(FakeGoogle.ANNA)).hasToString(HOME);

		var connection = browser.connection();
		assertThat(connection.path("signedIn").asBoolean()).isTrue();
		assertThat(connection.path("email").asString()).isEqualTo("anna@example.com");
		assertThat(connection.path("status").asString()).isEqualTo("ACTIVE");
		assertThat(connection.path("gmail").asString()).isEqualTo("GRANTED");
		assertThat(connection.path("calendar").asString()).isEqualTo("GRANTED");
		assertThat(google.tokenRequests.getFirst()).containsKey("code_verifier");
	}

	@Test
	void credentialsAppearNowhereReadable(CapturedOutput output) {
		browser.signIn(FakeGoogle.ANNA);
		String response = browser.get("/api/connection").body();

		List<String> secrets = new ArrayList<>(google.issuedTokens);
		secrets.add("refresh-subject-anna");
		secrets.add("test-client-secret");
		assertThat(secrets).hasSize(4);
		String stored = new String(storedRefreshToken(), StandardCharsets.ISO_8859_1);
		List<byte[]> session = jdbc.queryForList("SELECT attribute_bytes FROM spring_session_attributes",
				byte[].class);
		assertThat(session).isNotEmpty();
		for (String secret : secrets) {
			assertThat(output.getAll()).doesNotContain(secret);
			assertThat(response).doesNotContain(secret);
			assertThat(stored).doesNotContain(secret);
			assertThat(session)
				.allSatisfy((bytes) -> assertThat(new String(bytes, StandardCharsets.ISO_8859_1)).doesNotContain(secret));
		}
		assertThat(cipher.decrypt(storedRefreshToken())).isEqualTo("refresh-subject-anna");
	}

	@Test
	void decliningStoresNothing() {
		assertThat(browser.finishSignIn(browser.startSignIn(), "error=access_denied"))
			.hasToString(HOME + "?error=access_denied");

		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(count("oauth_credential")).isZero();
	}

	@Test
	void badCodeFailsWithoutDetails() {
		assertThat(browser.finishSignIn(browser.startSignIn(), "code=wrong"))
			.hasToString(HOME + "?error=sign_in_failed");

		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
	}

	@Test
	void missingPermissionIsReportedAndAskedForAgain() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email", FakeGoogle.GMAIL), "refresh-1");

		assertThat(browser.connection().path("gmail").asString()).isEqualTo("GRANTED");
		assertThat(browser.connection().path("calendar").asString()).isEqualTo("MISSING");
		assertThat(decoded(browser.startSignIn())).contains("prompt=consent");
	}

	@Test
	void neitherPermissionStillSignsInAndReportsBothMissing() {
		browser.signIn(FakeGoogle.ANNA, List.of("openid", "email"), "refresh-1");

		assertThat(browser.connection().path("gmail").asString()).isEqualTo("MISSING");
		assertThat(browser.connection().path("calendar").asString()).isEqualTo("MISSING");
	}

	@Test
	void laterSignInKeepsTheStoredTokenWhenGoogleSendsNone() {
		browser.signIn(FakeGoogle.ANNA);
		TestBrowser second = new TestBrowser(port, google);

		assertThat(decoded(second.startSignIn())).doesNotContain("prompt=");
		assertThat(second.signIn(FakeGoogle.ANNA, FakeGoogle.ALL_SCOPES, null)).hasToString(HOME);

		assertThat(second.connection().path("signedIn").asBoolean()).isTrue();
		assertThat(cipher.decrypt(storedRefreshToken())).isEqualTo("refresh-subject-anna");
	}

	@Test
	void firstSignInWithoutARefreshTokenFails() {
		assertThat(browser.signIn(FakeGoogle.ANNA, FakeGoogle.ALL_SCOPES, null))
			.hasToString(HOME + "?error=sign_in_failed");

		assertThat(browser.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(count("oauth_credential")).isZero();
		assertThat(count("app_user")).isZero();
	}

	@Test
	void anotherAccountIsRejectedAndItsAccessRevoked() {
		browser.signIn(FakeGoogle.ANNA);
		TestBrowser second = new TestBrowser(port, google);

		assertThat(second.signIn(FakeGoogle.BEN)).hasToString(HOME + "?error=account_mismatch");

		assertThat(second.connection().path("signedIn").asBoolean()).isFalse();
		assertThat(google.revokedTokens).containsExactly("refresh-subject-ben");
		assertThat(browser.connection().path("email").asString()).isEqualTo("anna@example.com");
		assertThat(jdbc.queryForList("SELECT email FROM app_user", String.class)).containsExactly("anna@example.com");
	}

	private byte[] storedRefreshToken() {
		return jdbc.queryForObject("SELECT encrypted_refresh_token FROM oauth_credential", byte[].class);
	}

	private static String decoded(URI uri) {
		return java.net.URLDecoder.decode(uri.toString(), StandardCharsets.UTF_8);
	}

}
