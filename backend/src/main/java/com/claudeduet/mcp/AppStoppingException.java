package com.claudeduet.mcp;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The app is being stopped and cannot read any more. The run stays open, so that the user can continue it. */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class AppStoppingException extends RuntimeException {

	AppStoppingException() {
		super("The app is being stopped");
	}

}
