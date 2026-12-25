package com.claudeduet.api;

import java.util.UUID;

import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.routing.InvalidPreviousRunException;
import com.claudeduet.routing.RunService;
import com.claudeduet.security.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Starts runs. The response comes after the run has ended. */
@RestController
@RequestMapping("/api/runs")
class RunController {

	/** PostgreSQL cannot store the character NUL. */
	record RunRequest(@NotBlank @Size(max = 2000) @Pattern(regexp = "[^\\x00]*") String request,
			UUID previousRunId) {
	}

	record RouteResponse(RoutePattern recommendedPattern, RoutePattern selectedPattern, String workflow,
			Double confidence, String reason) {
	}

	/** {@code route} is null when the model failed before a pattern was selected. */
	record RunResponse(UUID id, Run.Status status, String stopReason, String reply, RouteResponse route) {
	}

	record ErrorResponse(String code) {
	}

	private final RunService runService;

	RunController(RunService runsService) {
		this.runService = runsService;
	}

	@PostMapping
	RunResponse start(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody RunRequest body) {
		RunService.Result result = runService.start(user.userId(), body.request(), body.previousRunId());
		Run run = result.run();
		return new RunResponse(run.getId(), run.getStatus(), run.getStopReason(), run.getReply(),
				route(result.route()));
	}

	private static RouteResponse route(RouteDecision route) {
		return (route == null) ? null : new RouteResponse(route.getRecommendedPattern(), route.getSelectedPattern(),
				route.getWorkflow(), route.getConfidence(), route.getReason());
	}

	/** The standard error can repeat the request, so only a code is returned. */
	@ExceptionHandler({ MethodArgumentNotValidException.class, HttpMessageNotReadableException.class })
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidRequest() {
		return new ErrorResponse("INVALID_REQUEST");
	}

	@ExceptionHandler(InvalidPreviousRunException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidPreviousRun() {
		return new ErrorResponse("INVALID_PREVIOUS_RUN");
	}

}
