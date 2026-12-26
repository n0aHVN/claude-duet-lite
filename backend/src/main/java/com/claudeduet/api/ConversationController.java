package com.claudeduet.api;

import java.util.List;
import java.util.UUID;

import com.claudeduet.conversation.ConversationService;
import com.claudeduet.conversation.ConversationService.Latest;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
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
	 * {@code reply}, {@code status} and {@code stopReason} are null while there is no reply. {@code canContinue} stays false
	 * until interrupted runs can be continued (CDL-31).
	 */
	record MessageResponse(UUID runId, String request, String reply, Run.Status status, String stopReason,
			RouteResponse route, boolean canContinue) {
	}

	record ConversationResponse(UUID id, List<MessageResponse> messages) {
	}

	private final ConversationService conversations;

	ConversationController(ConversationService conversations) {
		this.conversations = conversations;
	}

	/** 204 when the user has no conversation yet. */
	@GetMapping("/latest")
	ResponseEntity<ConversationResponse> latest(@AuthenticationPrincipal SessionUser user) {
		return conversations.latest(user.userId())
			.map(ConversationController::response)
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	private static ConversationResponse response(Latest latest) {
		return new ConversationResponse(latest.id(), latest.messages().stream().map(ConversationController::message).toList());
	}

	private static MessageResponse message(Result result) {
		Run run = result.run();
		RouteDecision route = result.route();
		return new MessageResponse(run.getId(), run.getRequest(), run.getReply(), run.getStatus(), run.getStopReason(),
				(route == null) ? null
						: new RouteResponse(route.getSelectedPattern(), route.getWorkflow(), route.getReason()),
				false);
	}

}
