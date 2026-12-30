package com.claudeduet.api;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Card;
import com.claudeduet.common.UserClock;
import org.springframework.beans.factory.annotation.Value;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.conversation.ConversationService;
import com.claudeduet.conversation.ConversationService.Latest;
import com.claudeduet.conversation.ResumeService;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.routing.RunService.Result;
import com.claudeduet.security.SessionUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Shows the chat again after the page was loaded. New messages go to {@link RunController}. */
@RestController
@RequestMapping("/api/conversations")
class ConversationController {

	record RouteResponse(RoutePattern selectedPattern, String workflow, String reason) {
	}

	/**
	 * {@code reply}, {@code status} and {@code stopReason} are null while there is no reply. {@code canContinue} is true for
	 * the newest interrupted message, as long as {@link RunController} can continue it. {@code workers} is empty except for a
	 * review. {@code card} is null unless the message led to an email.
	 */
	record MessageResponse(UUID runId, String request, String reply, Run.Status status, String stopReason,
			RouteResponse route, List<SourceResponse> sources, List<WorkerResponse> workers, CardResponse card, boolean canContinue) {
	}

	record ConversationResponse(UUID id, List<MessageResponse> messages) {
	}

	private final ConversationService conversations;

	private final ResumeService resume;

	private final ApprovalService approvals;

	private final SpanRepository spans;

	private final ZoneId zone;

	ConversationController(ConversationService conversations, ResumeService resume, ApprovalService approvals,
			SpanRepository spans, 			@Value("${app.time-zone}") String zone) {
		this.conversations = conversations;
		this.resume = resume;
		this.approvals = approvals;
		this.spans = spans;
		this.zone = UserClock.of(zone).getZone();
	}

	/** 204 when the user has no conversation yet. */
	@GetMapping("/latest")
	ResponseEntity<ConversationResponse> latest(@AuthenticationPrincipal SessionUser user) {
		return conversations.latest(user.userId())
			.map(this::response)
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	private ConversationResponse response(Latest latest) {
		UUID continuable = resume.continuable(latest.messages().stream().map(Result::run).toList()).orElse(null);
		List<UUID> runs = latest.messages().stream().map(result -> result.run().getId()).toList();
		Map<UUID, List<WorkerResponse>> workers = WorkerResponse.of(spans, runs);
		Map<UUID, Card> cards = approvals.ofRuns(runs);
		return new ConversationResponse(latest.id(),
				latest.messages()
					.stream()
					.map(result -> message(result, workers.getOrDefault(result.run().getId(), List.of()),
							cards.get(result.run().getId()),
							result.run().getId().equals(continuable)))
					.toList());
	}

	private MessageResponse message(Result result, List<WorkerResponse> workers, Card card, boolean canContinue) {
		Run run = result.run();
		RouteDecision route = result.route();
		return new MessageResponse(run.getId(), run.getRequest(), run.getReply(), run.getStatus(), run.getStopReason(),
				(route == null) ? null
						: new RouteResponse(route.getSelectedPattern(), route.getWorkflow(), route.getReason()),
				SourceResponse.of(run, result.sources(), zone), workers,
				CardResponse.of(card, run, result.sources(), zone), canContinue);
	}

}
