package com.claudeduet.connectors;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.security.GoogleAccessException;
import com.claudeduet.security.GoogleAccessException.Reason;
import com.claudeduet.security.GoogleAccessTokens;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeGoogle.Failure;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoogleCallsTests {

	private static final FakeGoogle google = new FakeGoogle();

	private final UUID user = UUID.randomUUID();

	private final GoogleAccessTokens tokens = mock();

	private final GoogleConnectionService connections = mock();

	private final Gmail gmail = new Gmail.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(), null)
		.setRootUrl(google.url("/"))
		.setApplicationName("test")
		.build();

	@BeforeEach
	void connect() {
		google.reset();
		google.issuedTokens.add("token");
		google.addMessage("a1", "lan@example.com", "Alpha", List.of(), Map.of());
		when(tokens.forUser(user)).thenReturn("token");
		when(connections.find(user)).thenReturn(Optional.of(connection(FakeGoogle.GMAIL)));
		when(connections.findUsable(any(), any())).thenCallRealMethod();
	}

	private OAuthCredential connection(String scope) {
		return new OAuthCredential(user, new byte[0], Set.of(scope));
	}

	private String read(Duration limit) {
		return new GoogleCalls(tokens, connections, limit, Duration.ofMillis(1)).read(user, SourceType.GMAIL,
				FakeGoogle.GMAIL, session -> {
					try {
						return session.send(gmail.users().messages().get("me", "a1")).getId();
					}
					catch (IOException ex) {
						throw new IllegalStateException(ex);
					}
				});
	}

	private ConnectorException failure(Duration limit) {
		return catchThrowableOfType(ConnectorException.class, () -> read(limit));
	}

	private void assertFails(Code code, int requests) {
		ConnectorException failure = failure(Duration.ofSeconds(5));
		assertThat(failure.getCode()).isEqualTo(code);
		assertThat(failure.isRetryable()).isEqualTo(code == Code.CONNECTOR_UNAVAILABLE);
		assertThat(failure).hasMessageContaining("Gmail").hasNoCause();
		assertThat(failure.getMessage()).doesNotContain("secret detail", "token", "a1");
		assertThat(google.reads).hasSize(requests);
	}

	@ParameterizedTest
	@CsvSource({ "429,rateLimitExceeded", "500,backendError", "503,backendError", "403,rateLimitExceeded",
			"403,userRateLimitExceeded" })
	void retriesATemporaryFailureTwice(int status, String reason) {
		google.readFailures.addAll(List.of(new Failure(status, reason, null), new Failure(status, reason, null)));

		assertThat(read(Duration.ofSeconds(5))).isEqualTo("a1");
		assertThat(google.reads).hasSize(3);

		google.reads.clear();
		google.readFailures.addAll(List.of(new Failure(status, reason, null), new Failure(status, reason, null),
				new Failure(status, reason, null)));
		assertFails(Code.CONNECTOR_UNAVAILABLE, 3);
	}

	@ParameterizedTest
	@CsvSource({ "401,authError,PERMISSION_DENIED", "403,insufficientPermissions,PERMISSION_DENIED",
			"404,notFound,NOT_FOUND", "400,invalidArgument,INVALID_ARGUMENTS" })
	void neverRetriesOtherFailures(int status, String reason, Code code) {
		google.readFailures.add(new Failure(status, reason, null));

		assertFails(code, 1);
	}

	@Test
	void countsTheRetriesOfAllRequestsTogether() {
		google.readFailures.add(new Failure(503, "x", null));
		google.readFailures.add(new Failure(503, "x", null));
		GoogleCalls calls = new GoogleCalls(tokens, connections, Duration.ofSeconds(5), Duration.ofMillis(1));

		ConnectorException failure = catchThrowableOfType(ConnectorException.class,
				() -> calls.read(user, SourceType.GMAIL, FakeGoogle.GMAIL, session -> {
					try {
						session.send(gmail.users().messages().get("me", "a1"));
						google.readFailures.add(new Failure(503, "x", null));
						return session.send(gmail.users().messages().get("me", "a1"));
					}
					catch (IOException ex) {
						throw new IllegalStateException(ex);
					}
				}));

		assertThat(failure.getCode()).isEqualTo(Code.CONNECTOR_UNAVAILABLE);
		assertThat(google.reads).hasSize(4);
	}

	@Test
	void waitsAsLongAsGoogleAsks() {
		google.readFailures.add(new Failure(429, "x", "1"));
		Instant start = Instant.now();

		assertThat(read(Duration.ofSeconds(5))).isEqualTo("a1");

		assertThat(Duration.between(start, Instant.now())).isGreaterThanOrEqualTo(Duration.ofSeconds(1));
	}

	@Test
	void doesNotWaitLongerThanTheLimit() {
		Instant start = Instant.now();
		google.readFailures.add(new Failure(429, "x", "60"));
		assertFails(Code.CONNECTOR_UNAVAILABLE, 1);

		google.reads.clear();
		google.readFailures.add(new Failure(429, "x",
				DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.now(ZoneOffset.UTC).plusHours(1))));
		assertFails(Code.CONNECTOR_UNAVAILABLE, 1);

		assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(4));
	}

	@ParameterizedTest
	@ValueSource(strings = { "soon", "-5", "Thu, 24 Dec 2020 08:00:00 GMT" })
	void ignoresAWaitThatIsUnreadableOrOver(String value) {
		google.readFailures.add(new Failure(429, "x", value));

		assertThat(read(Duration.ofSeconds(5))).isEqualTo("a1");
	}

	@Test
	void stopsAtTheTimeLimit() {
		google.duringRead = () -> sleep(1500);
		Instant start = Instant.now();

		assertThat(failure(Duration.ofMillis(400)).getCode()).isEqualTo(Code.CONNECTOR_UNAVAILABLE);

		assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofMillis(1300));
	}

	@Test
	void retriesWhenGoogleGivesNoAccessTokenForNow() {
		when(tokens.forUser(user)).thenThrow(new GoogleAccessException(Reason.UNAVAILABLE, "down")).thenReturn("token");

		assertThat(read(Duration.ofSeconds(5))).isEqualTo("a1");
	}

	@Test
	void doesNotRetryWhenTheUserMustSignIn() {
		when(tokens.forUser(user)).thenThrow(new GoogleAccessException(Reason.REAUTH_REQUIRED, "sign in"));

		assertFails(Code.PERMISSION_DENIED, 0);
	}

	@Test
	void asksGoogleOnlyWithAConnectionAndItsPermission() {
		when(connections.find(user)).thenReturn(Optional.empty());
		assertFails(Code.PERMISSION_DENIED, 0);

		when(connections.find(user)).thenReturn(Optional.of(connection(FakeGoogle.CALENDAR)));
		assertFails(Code.PERMISSION_DENIED, 0);

		OAuthCredential expired = connection(FakeGoogle.GMAIL);
		expired.requireReauth();
		when(connections.find(any())).thenReturn(Optional.of(expired));
		assertFails(Code.PERMISSION_DENIED, 0);
	}

	@Test
	void discardsTheResultWhenTheConnectionWasReplaced() {
		OAuthCredential first = connection(FakeGoogle.GMAIL);
		sleep(5);
		when(connections.find(user)).thenReturn(Optional.of(first), Optional.of(connection(FakeGoogle.GMAIL)));

		assertFails(Code.PERMISSION_DENIED, 1);
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
