package com.claudeduet.api;

import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.approval.EmailSender;
import com.claudeduet.approval.EventInput;
import com.claudeduet.approval.EventMaker;
import com.claudeduet.approval.EventMaker.EventCheck;
import com.claudeduet.approval.InvalidContentException;
import com.claudeduet.approval.InvalidEventsException;
import com.claudeduet.approval.InvalidEventsException.EventProblem;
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

/** The buttons of a card. This is the only way to start a sending or to create an event. */
@RestController
@RequestMapping("/api/approvals")
class ApprovalController {

	/**
	 * What the user saw when they pressed the button. {@code subject} is only for a new email, and {@code events} are the
	 * ticked ones, only for a card with events.
	 */
	record ApproveRequest(String text, String subject, List<EventInput> events) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "ApproveRequest[]";
		}

	}

	record ErrorResponse(String code) {
	}

	record EventErrorResponse(String code, List<EventProblem> problems) {
	}

	record CheckResponse(List<EventCheck> events) {
	}

	/** The body does not fit this kind of card. */
	private static class InvalidRequestException extends RuntimeException {

	}

	private final ApprovalService approvals;

	private final EmailSender sender;

	private final EventMaker maker;

	private final RunRepository runs;

	private final EvidenceRepository evidence;

	private final ZoneId zone;

	ApprovalController(ApprovalService approvals, EmailSender sender, EventMaker maker, RunRepository runs, EvidenceRepository evidence,
			@Value("${app.time-zone}") String zone) {
		this.approvals = approvals;
		this.sender = sender;
		this.maker = maker;
		this.runs = runs;
		this.evidence = evidence;
		this.zone = UserClock.of(zone).getZone();
	}

	/** Answers after the result is known. A card that was decided before is returned as it is, and nothing is done. */
	@PostMapping("/{id}/approve")
	ResponseEntity<?> approve(@AuthenticationPrincipal SessionUser user, @PathVariable UUID id,
			@RequestBody ApproveRequest body) {
		Optional<Card> card = approvals.find(user.userId(), id);
		if (card.isEmpty()) {
			return response(card);
		}
		if (card.get().hasEvents()) {
			if (body.text() != null || body.subject() != null) {
				throw new InvalidRequestException();
			}
			return response(maker.approve(user.userId(), id, events(body)));
		}
		if (body.events() != null) {
			throw new InvalidRequestException();
		}
		return response(sender.approve(user.userId(), id, body.text(), body.subject()));
	}

	/** Looks for problems and overlaps of changed events. Saves and creates nothing. */
	@PostMapping("/{id}/check")
	ResponseEntity<?> check(@AuthenticationPrincipal SessionUser user, @PathVariable UUID id,
			@RequestBody ApproveRequest body) {
		return maker.look(user.userId(), id, events(body))
			.<ResponseEntity<?>>map(events -> ResponseEntity.ok(new CheckResponse(events)))
			.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(notFound()));
	}

	private static List<EventInput> events(ApproveRequest body) {
		List<EventInput> events = (body.events() != null) ? body.events() : List.of();
		if (events.stream().anyMatch(Objects::isNull)) {
			throw new InvalidRequestException();
		}
		return events;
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

	@ExceptionHandler(InvalidEventsException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	EventErrorResponse invalidEvents(InvalidEventsException ex) {
		return new EventErrorResponse("INVALID_EVENTS", ex.getProblems());
	}

	/** The standard error can repeat the text, so only a code is returned. */
	@ExceptionHandler({ HttpMessageNotReadableException.class, InvalidRequestException.class })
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
