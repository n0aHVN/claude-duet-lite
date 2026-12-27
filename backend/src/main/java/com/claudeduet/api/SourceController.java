package com.claudeduet.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Email;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassageRepository;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Opens one source of a reply: exactly the passages that the answer is based on. The email is read again, so a deleted one
 * is not shown. Contract: specs/004-daily-brief-skills/contracts/open-source.md
 */
@RestController
@RequestMapping("/api/runs/{runId}/evidence")
class SourceController {

	enum TextState {

		SHOWN,
		/** The email was deleted or is in the trash. */
		GONE,
		/** Gmail cannot be read now. */
		UNAVAILABLE,
		/** An event has no text. */
		NONE

	}

	/** What does not belong to the type is null. */
	record OpenedSource(SourceType type, String sender, String subject, Instant sentAt, String title, Instant startsAt,
			Instant endsAt, Boolean allDay, Instant retrievedAt, List<String> text, TextState textState, String gmailUrl) {
	}

	record ErrorResponse(String code) {
	}

	private static final class SourceNotFoundException extends RuntimeException {

		private SourceNotFoundException() {
			super("There is no such source", null, false, false);
		}

	}

	private static final String GMAIL_URL = "https://mail.google.com/mail/#all/";

	private final RunRepository runs;

	private final EvidenceRepository evidence;

	private final EvidencePassageRepository passages;

	private final KeptEmails kept;

	private final ToolExecutor tools;

	SourceController(RunRepository runs, EvidenceRepository evidence, EvidencePassageRepository passages, KeptEmails kept,
			ToolExecutor tools) {
		this.runs = runs;
		this.evidence = evidence;
		this.passages = passages;
		this.kept = kept;
		this.tools = tools;
	}

	@GetMapping("/{position}")
	OpenedSource open(@AuthenticationPrincipal SessionUser user, @PathVariable UUID runId, @PathVariable int position) {
		Evidence source = runs.findById(runId)
			.filter(run -> run.getUserId().equals(user.userId()))
			.flatMap(run -> evidence.findById(new Evidence.Key(runId, position)))
			.orElseThrow(SourceNotFoundException::new);
		if (source.getSourceType() != SourceType.GMAIL) {
			return opened(source, List.of(), TextState.NONE);
		}
		ToolResult result = tools.openSource(runId, source.getProviderId());
		if (result.error()) {
			return opened(source, List.of(),
					Code.NOT_FOUND.name().equals(result.errorCode()) ? TextState.GONE : TextState.UNAVAILABLE);
		}
		String text = result.content().path("records").path(0).path("excerpt").asString("");
		List<String> shown = shown(user.userId(), source, text);
		return opened(source, shown, shown.isEmpty() ? TextState.UNAVAILABLE : TextState.SHOWN);
	}

	/** The passages, or the preview when the answer used only that. */
	private List<String> shown(UUID userId, Evidence source, String text) {
		List<String> found = passages
			.findByKeyRunIdAndKeyPositionOrderByKeyStart(source.getKey().runId(), source.getKey().position())
			.stream()
			.filter(passage -> passage.getKey().start() + passage.getLength() <= text.length())
			.map(passage -> text.substring(passage.getKey().start(), passage.getKey().start() + passage.getLength()))
			.toList();
		if (!found.isEmpty()) {
			return found;
		}
		return Optional.ofNullable(kept.find(userId, List.of(source.getProviderId())).get(source.getProviderId()))
			.map(Email::preview)
			.filter(preview -> !preview.isBlank())
			.map(List::of)
			.orElse(List.of());
	}

	private static OpenedSource opened(Evidence source, List<String> text, TextState state) {
		String url = (source.getSourceType() == SourceType.GMAIL && state != TextState.GONE)
				? GMAIL_URL + source.getProviderId() : null;
		return new OpenedSource(source.getSourceType(), source.getSender(), source.getSubject(), source.getSentAt(),
				source.getTitle(), source.getStartsAt(), source.getEndsAt(), source.getAllDay(), source.getRetrievedAt(), text,
				state, url);
	}

	/** The same answer for an unknown source and for one of another user. */
	@ExceptionHandler({ SourceNotFoundException.class, MethodArgumentTypeMismatchException.class })
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ErrorResponse notFound() {
		return new ErrorResponse("SOURCE_NOT_FOUND");
	}

}
