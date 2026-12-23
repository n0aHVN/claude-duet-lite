package com.claudeduet.security;

import java.io.Serializable;
import java.util.UUID;

import org.springframework.security.core.AuthenticatedPrincipal;

/** All that a browser session knows about the user. Google's login object is never stored there. */
public record SessionUser(UUID userId, String email) implements AuthenticatedPrincipal, Serializable {

	/** Spring Session finds a user's sessions by this name. */
	@Override
	public String getName() {
		return userId.toString();
	}

}
