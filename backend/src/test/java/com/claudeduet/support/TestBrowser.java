package com.claudeduet.support;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.claudeduet.support.FakeGoogle.Account;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A browser with one cookie, which does not follow redirects by itself. */
public class TestBrowser {

	private static final HttpClient HTTP = HttpClient.newHttpClient();

	private static final JsonMapper JSON = new JsonMapper();

	private final int port;

	private final FakeGoogle google;

	public String cookie;

	public String setCookieHeader;

	public TestBrowser(int port, FakeGoogle google) {
		this.port = port;
		this.google = google;
	}

	public HttpResponse<String> get(String path) {
		return send("GET", path, null);
	}

	/** Sends the CSRF token that {@code GET /api/connection} returns, as the frontend does. */
	public HttpResponse<String> sendWithCsrf(String method, String path) {
		return send(method, path, csrfToken());
	}

	public HttpResponse<String> postJson(String path, String json) {
		return send("POST", path, csrfToken(), json);
	}

	private String csrfToken() {
		return connection().path("csrf").path("token").asString();
	}

	public HttpResponse<String> send(String method, String path, String csrf) {
		return send(method, path, csrf, null);
	}

	public HttpResponse<String> send(String method, String path, String csrf, String json) {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
			.method(method, (json != null) ? BodyPublishers.ofString(json) : BodyPublishers.noBody());
		if (json != null) {
			request.header("Content-Type", "application/json");
		}
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		if (csrf != null) {
			request.header("X-CSRF-TOKEN", csrf);
		}
		try {
			HttpResponse<String> response = HTTP.send(request.build(), BodyHandlers.ofString());
			response.headers().firstValue("Set-Cookie").ifPresent((header) -> {
				setCookieHeader = header;
				cookie = header.split(";", 2)[0];
			});
			return response;
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(ex);
		}
	}

	public JsonNode connection() {
		return JSON.readTree(get("/api/connection").body());
	}

	public URI startSignIn() {
		return location(get("/oauth2/authorization/google"));
	}

	public URI signIn(Account account, List<String> scopes, String refreshToken) {
		URI request = startSignIn();
		return finishSignIn(request, "code=" + google.approve(request, account, scopes, refreshToken));
	}

	public URI signIn(Account account) {
		return signIn(account, FakeGoogle.ALL_SCOPES, "refresh-" + account.subject());
	}

	public URI finishSignIn(URI authorizationRequest, String result) {
		String state = UriComponentsBuilder.fromUri(authorizationRequest).build().getQueryParams().getFirst("state");
		String decoded = java.net.URLDecoder.decode(state, StandardCharsets.UTF_8);
		return location(get("/login/oauth2/code/google?" + result + "&state="
				+ URLEncoder.encode(decoded, StandardCharsets.UTF_8)));
	}

	private static URI location(HttpResponse<String> response) {
		return URI.create(response.headers()
			.firstValue("Location")
			.orElseThrow(() -> new AssertionError("No redirect: " + response.statusCode())));
	}

}
