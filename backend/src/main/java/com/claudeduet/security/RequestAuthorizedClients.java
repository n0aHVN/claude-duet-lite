package com.claudeduet.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/**
 * Hands Google's tokens to the sign-in handler within one request and keeps them nowhere else.
 * Spring's own implementations would keep them in plain text.
 */
class RequestAuthorizedClients implements OAuth2AuthorizedClientRepository {

	private static final String ATTRIBUTE = RequestAuthorizedClients.class.getName();

	static OAuth2AuthorizedClient get(HttpServletRequest request) {
		return (OAuth2AuthorizedClient) request.getAttribute(ATTRIBUTE);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String clientRegistrationId,
			Authentication principal, HttpServletRequest request) {
		return (T) get(request);
	}

	@Override
	public void saveAuthorizedClient(OAuth2AuthorizedClient authorizedClient, Authentication principal,
			HttpServletRequest request, HttpServletResponse response) {
		request.setAttribute(ATTRIBUTE, authorizedClient);
	}

	@Override
	public void removeAuthorizedClient(String clientRegistrationId, Authentication principal,
			HttpServletRequest request, HttpServletResponse response) {
		request.removeAttribute(ATTRIBUTE);
	}

}
