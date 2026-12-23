package com.claudeduet.security;

import java.io.IOException;

import com.claudeduet.persistence.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

/** Finishes a Google sign-in and returns the browser to the frontend. */
@Component
public class GoogleSignInHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

	private static final Logger log = LoggerFactory.getLogger(GoogleSignInHandler.class);

	private final GoogleConnectionService connections;

	private final String homeUrl;

	private final HttpSessionSecurityContextRepository securityContexts = new HttpSessionSecurityContextRepository();

	public GoogleSignInHandler(GoogleConnectionService connections, @Value("${app.frontend-url}") String frontendUrl) {
		this.connections = connections;
		this.homeUrl = frontendUrl + "/";
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		OidcUser googleUser = (OidcUser) authentication.getPrincipal();
		OAuth2AuthorizedClient client = RequestAuthorizedClients.get(request);
		String refreshToken = (client.getRefreshToken() != null) ? client.getRefreshToken().getTokenValue() : null;
		try {
			AppUser user = connections.connect(googleUser.getSubject(), googleUser.getEmail(), refreshToken,
					client.getAccessToken().getScopes());
			replaceGoogleLogin(new SessionUser(user.getId(), user.getEmail()), request, response);
			response.sendRedirect(homeUrl);
		}
		catch (AccountMismatchException ex) {
			connections.revokeUnused((refreshToken != null) ? refreshToken : client.getAccessToken().getTokenValue());
			reject(request, response, "account_mismatch");
		}
		catch (RuntimeException ex) {
			log.error("Could not save the Google connection: {}", ex.getClass().getSimpleName());
			reject(request, response, "sign_in_failed");
		}
	}

	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		String code = (exception instanceof OAuth2AuthenticationException ex) ? ex.getError().getErrorCode()
				: exception.getClass().getSimpleName();
		if (OAuth2ErrorCodes.ACCESS_DENIED.equals(code)) {
			response.sendRedirect(homeUrl + "?error=access_denied");
			return;
		}
		// The code can come from the URL, so anything unusual is removed before logging
		log.warn("Google sign-in failed: {}", code.replaceAll("[^\\w.-]", "_"));
		response.sendRedirect(homeUrl + "?error=sign_in_failed");
	}

	/**
	 * Spring has already put Google's login object, including the ID token, in the session. It is
	 * overwritten here, before the session is written to the database at the end of the request.
	 */
	private void replaceGoogleLogin(SessionUser user, HttpServletRequest request, HttpServletResponse response) {
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null,
				AuthorityUtils.createAuthorityList("ROLE_USER")));
		SecurityContextHolder.setContext(context);
		securityContexts.saveContext(context, request, response);
	}

	private void reject(HttpServletRequest request, HttpServletResponse response, String error) throws IOException {
		SecurityContextHolder.clearContext();
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		response.sendRedirect(homeUrl + "?error=" + error);
	}

}
