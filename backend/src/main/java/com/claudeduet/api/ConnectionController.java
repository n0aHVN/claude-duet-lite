package com.claudeduet.api;

import java.util.Set;

import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.security.SessionUser;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The Google connection and the browser session, as seen by the frontend. */
@RestController
@RequestMapping("/api")
class ConnectionController {

	enum Access {

		GRANTED, MISSING

	}

	record Csrf(String header, String token) {
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record ConnectionResponse(boolean signedIn, String email, OAuthCredential.Status status, Access gmail,
			Access sending, Access calendar, Access creating, Csrf csrf) {

		static final ConnectionResponse SIGNED_OUT = new ConnectionResponse(false, null, null, null, null, null, null,
				null);

	}

	record DisconnectResponse(boolean googleRevoked) {
	}

	private final GoogleConnectionService connections;

	ConnectionController(GoogleConnectionService connections) {
		this.connections = connections;
	}

	@GetMapping("/connection")
	ConnectionResponse connection(@AuthenticationPrincipal SessionUser user, CsrfToken csrf) {
		if (user == null) {
			return ConnectionResponse.SIGNED_OUT;
		}
		return connections.find(user.userId())
			.map((connection) -> new ConnectionResponse(true, user.email(), connection.getStatus(),
					access(connection.getGrantedScopes(), GoogleConnectionService.GMAIL_SCOPE),
					access(connection.getGrantedScopes(), GoogleConnectionService.GMAIL_SEND_SCOPE),
					access(connection.getGrantedScopes(), GoogleConnectionService.CALENDAR_SCOPE),
					access(connection.getGrantedScopes(), GoogleConnectionService.CALENDAR_WRITE_SCOPE),
					new Csrf(csrf.getHeaderName(), csrf.getToken())))
			.orElse(ConnectionResponse.SIGNED_OUT);
	}

	@PostMapping("/session/sign-out")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void signOut(HttpServletRequest request) {
		endSession(request);
	}

	@DeleteMapping("/connection")
	DisconnectResponse disconnect(@AuthenticationPrincipal SessionUser user, HttpServletRequest request) {
		boolean googleRevoked = connections.disconnect(user.userId());
		endSession(request);
		return new DisconnectResponse(googleRevoked);
	}

	private static Access access(Set<String> granted, String scope) {
		return granted.contains(scope) ? Access.GRANTED : Access.MISSING;
	}

	private static void endSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

}
