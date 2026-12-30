package com.claudeduet.api;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.common.UserClock;
import org.springframework.beans.factory.annotation.Value;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.claudeduet.conversation.ConversationService;
import com.claudeduet.conversation.InvalidConversationException;
import com.claudeduet.conversation.ResumeService;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.routing.RunActiveException;
import com.claudeduet.routing.RunService;
import com.claudeduet.security.SessionUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Takes the messages of the user. The response comes after the run has ended. */
@RestController
@RequestMapping("/api/runs")
class RunController {

	/** Without {@code conversationId} a new conversation starts. PostgreSQL cannot store the character NUL. */
	record RunRequest(@NotBlank @Size(max = 2000) @Pattern(regexp = "[^\\x00]*") String request,
			UUID conversationId) {
	}

	record RouteResponse(RoutePattern recommendedPattern, RoutePattern selectedPattern, String workflow,
			Double confidence, String reason) {
	}

	/**
	 * {@code route} is null when the model failed before a pattern was selected. {@code workers} is empty except for a review.
	 * {@code card} is null unless the run wrote an email.
	 */
	record RunResponse(UUID id, UUID conversationId, Run.Status status, String stopReason, String reply, RouteResponse route,
			List<SourceResponse> sources, List<WorkerResponse> workers, CardResponse card) {
	}

	record ErrorResponse(String code) {
	}

	private final ConversationService conversations;

	private final ResumeService resume;

	private final ApprovalService approvals;

	private final SpanRepository spans;

	private final ZoneId zone;

	RunController(ConversationService conversations, ResumeService resume, ApprovalService approvals,
			SpanRepository spans, 			@Value("${app.time-zone}") String zone) {
		this.conversations = conversations;
		this.resume = resume;
		this.approvals = approvals;
		this.spans = spans;
		this.zone = UserClock.of(zone).getZone();
	}

	@PostMapping
	RunResponse start(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody RunRequest body) {
		return response(conversations.send(user.userId(), body.request(), body.conversationId()));
	}

	/** Continues an interrupted run. One that has ended gives its earlier answer, and nothing runs. */
	@PostMapping("/{id}/resume")
	ResponseEntity<?> resume(@AuthenticationPrincipal SessionUser user, @PathVariable UUID id) {
		return resume.resume(user.userId(), id)
			.<ResponseEntity<?>>map(result -> ResponseEntity.ok(response(result)))
			.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("RUN_NOT_FOUND")));
	}

	private RunResponse response(RunService.Result result) {
		Run run = result.run();
		return new RunResponse(run.getId(), run.getConversationId(), run.getStatus(), run.getStopReason(),
				run.getReply(), route(result.route()), SourceResponse.of(run, result.sources(), zone),
				WorkerResponse.of(spans, List.of(run.getId())).getOrDefault(run.getId(), List.of()),
				CardResponse.of(approvals.ofRuns(List.of(run.getId())).get(run.getId()), run, result.sources(), zone));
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

	@ExceptionHandler(RunActiveException.class)
	@ResponseStatus(HttpStatus.CONFLICT)
	ErrorResponse runActive() {
		return new ErrorResponse("RUN_ACTIVE");
	}

	@ExceptionHandler(InvalidConversationException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidConversation() {
		return new ErrorResponse("INVALID_CONVERSATION");
	}

}
