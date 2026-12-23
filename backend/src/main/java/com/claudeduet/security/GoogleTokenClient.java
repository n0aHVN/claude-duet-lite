package com.claudeduet.security;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import com.claudeduet.security.GoogleAccessException.Reason;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Calls Google's token refresh and revoke endpoints. Makes one attempt; callers decide on retries. */
@Component
public class GoogleTokenClient {

	public record AccessToken(String value, Instant expiresAt) {
	}

	private record TokenResponse(@JsonProperty("access_token") String accessToken,
			@JsonProperty("expires_in") long expiresIn) {
	}

	private record ErrorResponse(String error) {
	}

	private final ClientRegistration google;

	private final String revokeUri;

	private final RestClient http;

	public GoogleTokenClient(ClientRegistrationRepository registrations,
			@Value("${app.google.revoke-uri}") String revokeUri) {
		this.google = registrations.findByRegistrationId("google");
		this.revokeUri = revokeUri;
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		this.http = RestClient.builder().requestFactory(requestFactory).build();
	}

	public AccessToken refresh(String refreshToken) {
		TokenResponse response;
		try {
			response = post(google.getProviderDetails().getTokenUri(),
					Map.of("grant_type", "refresh_token", "refresh_token", refreshToken, "client_id",
							google.getClientId(), "client_secret", google.getClientSecret()))
				.body(TokenResponse.class);
		}
		catch (RestClientResponseException ex) {
			if ("invalid_grant".equals(errorCode(ex))) {
				throw new GoogleAccessException(Reason.REAUTH_REQUIRED, "Google access expired or was cancelled");
			}
			throw new GoogleAccessException(Reason.UNAVAILABLE,
					"Google token request failed with status " + ex.getStatusCode().value());
		}
		catch (RestClientException ex) {
			throw new GoogleAccessException(Reason.UNAVAILABLE, "Google token request failed");
		}
		if (response == null || response.accessToken() == null) {
			throw new GoogleAccessException(Reason.UNAVAILABLE, "Google returned no access token");
		}
		return new AccessToken(response.accessToken(), Instant.now().plusSeconds(response.expiresIn()));
	}

	/** Returns whether the token no longer works at Google. */
	public boolean revoke(String token) {
		try {
			post(revokeUri, Map.of("token", token)).toBodilessEntity();
			return true;
		}
		catch (RestClientResponseException ex) {
			return "invalid_token".equals(errorCode(ex)); // already expired or cancelled
		}
		catch (RestClientException ex) {
			return false;
		}
	}

	private RestClient.ResponseSpec post(String uri, Map<String, String> fields) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		fields.forEach(form::add);
		return http.post().uri(uri).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve();
	}

	private static String errorCode(RestClientResponseException ex) {
		try {
			ErrorResponse body = ex.getResponseBodyAs(ErrorResponse.class);
			return (body != null) ? body.error() : null;
		}
		catch (RuntimeException unreadable) {
			return null;
		}
	}

}
