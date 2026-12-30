package com.claudeduet.api;

import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.EmailSender;
import com.claudeduet.approval.InvalidContentException;
import com.claudeduet.common.UserClock;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.security.SessionUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** The two buttons of a card. This is the only way to start a sending. */
@RestController
@RequestMapping("/api/approvals")
class ApprovalController {

	/** What the user saw when they pressed the button. {@code subject} is only for a new email. */
	record ApproveRequest(String text, String subject) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "ApproveRequest[]";
		}

	}

	record ErrorResponse(String code) {
	}

	private final ApprovalService approvals;

	private final EmailSender sender;

	private final RunRepository runs;

	private final EvidenceRepository evidence;

	private final ZoneId zone;

	ApprovalController(ApprovalService approvals, EmailSender sender, RunRepository runs, EvidenceRepository evidence,
			@Value("${app.time-zone}") String zone) {
		this.approvals = approvals;
		this.sender = sender;
		this.runs = runs;
		this.evidence = evidence;
		this.zone = UserClock.of(zone).getZone();
	}

	/** Answers after the result is known. A card that was decided before is returned as it is, and nothing is sent. */
	@PostMapping("/{id}/approve")
	ResponseEntity<?> approve(@AuthenticationPrincipal SessionUser user, @PathVariable UUID id,
			@RequestBody ApproveRequest body) {
		return response(sender.approve(user.userId(), id, body.text(), body.subject()));
	}

	@PostMapping("/{id}/deny")
	ResponseEntity<?> deny(@AuthenticationPrincipal SessionUser user, @PathVariable UUID id) {
		return response(approvals.deny(user.userId(), id));
	}

	private ResponseEntity<?> response(Optional<Card> card) {
		return card.<ResponseEntity<?>>map(found -> {
			Run run = runs.findById(found.runId()).orElseThrow();
			return ResponseEntity
				.ok(CardResponse.of(found, run, evidence.findByKeyRunIdInOrderByKeyPosition(List.of(run.getId())), zone));
		}).orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(notFound()));
	}

	@ExceptionHandler(InvalidContentException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidContent(InvalidContentException ex) {
		return new ErrorResponse(ex.getMessage());
	}

	/** The standard error can repeat the text, so only a code is returned. */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ErrorResponse invalidRequest() {
		return new ErrorResponse("INVALID_REQUEST");
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErrorResponse notFound() {
		return new ErrorResponse("APPROVAL_NOT_FOUND");
	}

}
