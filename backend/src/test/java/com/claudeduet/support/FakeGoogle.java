package com.claudeduet.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

/** Local stand-in for Google's sign-in, token and revoke endpoints. Synthetic data only. */
public final class FakeGoogle {

	public static final String GMAIL = "https://www.googleapis.com/auth/gmail.readonly";

	public static final String CALENDAR = "https://www.googleapis.com/auth/calendar.events.readonly";

	public static final List<String> ALL_SCOPES = List.of("openid", "email", "profile", GMAIL, CALENDAR);

	public record Account(String subject, String email) {
	}

	public static final Account ANNA = new Account("subject-anna", "anna@example.com");

	public static final Account BEN = new Account("subject-ben", "ben@example.com");

	private record Grant(Account account, List<String> scopes, String refreshToken, String nonce) {
	}

	private final JsonMapper json = new JsonMapper();

	private final HttpServer server;

	private final RSAKey key;

	private final Map<String, Grant> grantsByCode = new ConcurrentHashMap<>();

	private final Map<String, Account> accountsByAccessToken = new ConcurrentHashMap<>();

	/** Every access and ID token handed out, for leak checks. */
	public final List<String> issuedTokens = new CopyOnWriteArrayList<>();

	public final List<Map<String, String>> tokenRequests = new CopyOnWriteArrayList<>();

	public final List<String> revokedTokens = new CopyOnWriteArrayList<>();

	public volatile int revokeStatus;

	public volatile int refreshStatus;

	public volatile String refreshError;

	public volatile int accessTokenSeconds;

	/** Runs while a refresh is being answered. */
	public volatile Runnable duringRefresh;

	public FakeGoogle() {
		try {
			key = new RSAKeyGenerator(2048).keyID("test-key").generate();
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		reset();
		server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		server.createContext("/certs",
				(exchange) -> reply(exchange, 200, new JWKSet(key.toPublicJWK()).toJSONObject()));
		server.createContext("/auth", this::autoApprove);
		server.createContext("/token", this::token);
		server.createContext("/revoke", this::revoke);
		server.createContext("/userinfo", this::userInfo);
		server.start();
	}

	public void reset() {
		grantsByCode.clear();
		accountsByAccessToken.clear();
		issuedTokens.clear();
		tokenRequests.clear();
		revokedTokens.clear();
		revokeStatus = 200;
		refreshStatus = 200;
		refreshError = null;
		accessTokenSeconds = 3600;
		duringRefresh = () -> {
		};
	}

	public String url(String path) {
		return "http://127.0.0.1:" + server.getAddress().getPort() + path;
	}

	/** Google-related settings that point the application at this server. */
	public Map<String, String> properties() {
		Map<String, String> properties = new LinkedHashMap<>();
		String provider = "spring.security.oauth2.client.provider.google.";
		properties.put(provider + "authorization-uri", url("/auth"));
		properties.put(provider + "token-uri", url("/token"));
		properties.put(provider + "jwk-set-uri", url("/certs"));
		properties.put(provider + "user-info-uri", url("/userinfo"));
		properties.put("app.google.revoke-uri", url("/revoke"));
		return properties;
	}

	/** The person approves the consent page; returns the one-time code. */
	public String approve(URI authorizationRequest, Account account, List<String> scopes, String refreshToken) {
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(authorizationRequest)
			.build()
			.getQueryParams();
		String code = "code-" + UUID.randomUUID();
		grantsByCode.put(code, new Grant(account, scopes, refreshToken, query.getFirst("nonce")));
		return code;
	}

	/** Consent page for {@code TestBackendApplication}: Anna approves everything at once. */
	private void autoApprove(HttpExchange exchange) throws IOException {
		URI request = exchange.getRequestURI();
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request).build().getQueryParams();
		String code = approve(request, ANNA, ALL_SCOPES, "refresh-" + UUID.randomUUID());
		exchange.getResponseHeaders()
			.add("Location", decode(query.getFirst("redirect_uri")) + "?code=" + code + "&state="
					+ query.getFirst("state"));
		exchange.sendResponseHeaders(302, -1);
		exchange.close();
	}

	public long refreshCount() {
		return tokenRequests.stream().filter((form) -> "refresh_token".equals(form.get("grant_type"))).count();
	}

	private void token(HttpExchange exchange) throws IOException {
		Map<String, String> form = form(exchange);
		tokenRequests.add(form);
		if ("refresh_token".equals(form.get("grant_type"))) {
			duringRefresh.run();
			if (refreshStatus != 200) {
				reply(exchange, refreshStatus, Map.of("error", String.valueOf(refreshError)));
				return;
			}
			reply(exchange, 200, Map.of("access_token", newToken("access-"), "token_type", "Bearer", "expires_in",
					accessTokenSeconds));
			return;
		}
		Grant grant = grantsByCode.remove(form.getOrDefault("code", ""));
		if (grant == null) {
			reply(exchange, 400, Map.of("error", "invalid_grant"));
			return;
		}
		String accessToken = newToken("access-");
		accountsByAccessToken.put(accessToken, grant.account());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("access_token", accessToken);
		body.put("id_token", idToken(grant));
		body.put("token_type", "Bearer");
		body.put("expires_in", accessTokenSeconds);
		body.put("scope", String.join(" ", grant.scopes()));
		if (grant.refreshToken() != null) {
			body.put("refresh_token", grant.refreshToken());
		}
		reply(exchange, 200, body);
	}

	private void revoke(HttpExchange exchange) throws IOException {
		revokedTokens.add(form(exchange).get("token"));
		reply(exchange, revokeStatus, Map.of());
	}

	private void userInfo(HttpExchange exchange) throws IOException {
		String header = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization"));
		Account account = accountsByAccessToken.get(header.replace("Bearer ", ""));
		if (account == null) {
			reply(exchange, 401, Map.of());
			return;
		}
		reply(exchange, 200, Map.of("sub", account.subject(), "email", account.email()));
	}

	private String idToken(Grant grant) {
		Instant now = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer("https://accounts.google.com")
			.subject(grant.account().subject())
			.audience("test-client")
			.claim("email", grant.account().email())
			.claim("nonce", grant.nonce())
			.issueTime(Date.from(now))
			.expirationTime(Date.from(now.plusSeconds(3600)))
			.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
				claims);
		try {
			jwt.sign(new RSASSASigner(key));
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
		String value = jwt.serialize();
		issuedTokens.add(value);
		return value;
	}

	private String newToken(String prefix) {
		String token = prefix + UUID.randomUUID();
		issuedTokens.add(token);
		return token;
	}

	private static Map<String, String> form(HttpExchange exchange) throws IOException {
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		Map<String, String> form = new LinkedHashMap<>();
		for (String pair : body.split("&")) {
			String[] parts = pair.split("=", 2);
			form.put(decode(parts[0]), (parts.length > 1) ? decode(parts[1]) : "");
		}
		return form;
	}

	private static String decode(String value) {
		return URLDecoder.decode(value, StandardCharsets.UTF_8);
	}

	private void reply(HttpExchange exchange, int status, Object body) throws IOException {
		byte[] bytes = json.writeValueAsBytes(body);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

}
