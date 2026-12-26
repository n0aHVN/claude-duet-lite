package com.claudeduet.security;

import java.io.IOException;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.web.SecurityFilterChain;

/** Who may call what. CSRF protection stays on, because other local ports share our cookies. */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	/**
	 * The MCP server, for this backend only: a browser session does not help. CSRF protection is not needed, because a
	 * browser never sends the secret by itself.
	 */
	@Bean
	@Order(1)
	SecurityFilterChain mcpFilterChain(HttpSecurity http, McpSecret secret) throws Exception {
		return http.securityMatcher(McpSecret.PATH)
			.authorizeHttpRequests((requests) -> requests.anyRequest()
				.access((user, context) -> new AuthorizationDecision(
						secret.matches(context.getRequest().getHeader(HttpHeaders.AUTHORIZATION)))))
			.exceptionHandling((errors) -> errors
				.authenticationEntryPoint((request, response, ex) -> notSignedIn(response))
				.accessDeniedHandler((request, response, ex) -> notSignedIn(response)))
			.sessionManagement((sessions) -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(CsrfConfigurer::disable)
			.requestCache(RequestCacheConfigurer::disable)
			.logout(LogoutConfigurer::disable)
			.build();
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, GoogleSignInHandler signInHandler,
			OAuth2AuthorizationRequestResolver authorizationRequestResolver) throws Exception {
		return http
			.authorizeHttpRequests((requests) -> requests.dispatcherTypeMatchers(DispatcherType.ERROR)
				.permitAll()
				.requestMatchers("/actuator/health")
				.permitAll()
				.requestMatchers(HttpMethod.GET, "/api/connection")
				.permitAll()
				.requestMatchers("/api/**")
				.authenticated()
				.anyRequest()
				.denyAll())
			.oauth2Login((login) -> login
				.authorizationEndpoint(
						(endpoint) -> endpoint.authorizationRequestResolver(authorizationRequestResolver))
				.authorizedClientRepository(new RequestAuthorizedClients())
				.successHandler(signInHandler)
				.failureHandler(signInHandler))
			.exceptionHandling((errors) -> errors
				.authenticationEntryPoint((request, response, ex) -> notSignedIn(response))
				.accessDeniedHandler((request, response, ex) -> {
					Authentication user = SecurityContextHolder.getContext().getAuthentication();
					if (user != null && user.getPrincipal() instanceof SessionUser) {
						reply(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN");
					}
					else {
						notSignedIn(response);
					}
				}))
			.requestCache(RequestCacheConfigurer::disable)
			.logout(LogoutConfigurer::disable)
			.build();
	}

	@Bean
	OAuth2AuthorizationRequestResolver authorizationRequestResolver(ClientRegistrationRepository registrations,
			GoogleConnectionService connections) {
		DefaultOAuth2AuthorizationRequestResolver resolver = new DefaultOAuth2AuthorizationRequestResolver(
				registrations);
		resolver.setAuthorizationRequestCustomizer((request) -> request.additionalParameters((parameters) -> {
			parameters.put("access_type", "offline");
			if (connections.needsConsent()) {
				parameters.put("prompt", "consent");
			}
		}));
		return resolver;
	}

	private static void notSignedIn(HttpServletResponse response) throws IOException {
		reply(response, HttpServletResponse.SC_UNAUTHORIZED, "NOT_SIGNED_IN");
	}

	private static void reply(HttpServletResponse response, int status, String code) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write("{\"code\":\"" + code + "\"}");
	}

}
