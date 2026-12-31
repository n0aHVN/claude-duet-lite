package com.claudeduet.api;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.claudeduet.common.UserClock;
import com.claudeduet.conversation.ConversationService;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.security.SessionUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Messages that the app wrote itself, for a page that is open. Contract: specs/014-email-watch/contracts/api.md */
@RestController
@RequestMapping("/api/messages")
class MessageController {

	record AppMessageResponse(UUID conversationId, MessageResponse message) {
	}

	private final ConversationService conversations;

	private final RunRepository runs;

	private final ZoneId zone;

	MessageController(ConversationService conversations, RunRepository runs, @Value("${app.time-zone}") String zone) {
		this.conversations = conversations;
		this.runs = runs;
		this.zone = UserClock.of(zone).getZone();
	}

	/** Those that no page has shown yet, oldest first. */
	@GetMapping
	List<AppMessageResponse> unread(@AuthenticationPrincipal SessionUser user) {
		return conversations.unread(user.userId())
			.stream()
			.map(result -> new AppMessageResponse(result.run().getConversationId(),
					MessageResponse.of(result, List.of(), null, false, zone)))
			.toList();
	}

	/** 404 when the user has no such app message. */
	@PostMapping("/{runId}/read")
	ResponseEntity<Void> read(@PathVariable UUID runId, @AuthenticationPrincipal SessionUser user) {
		return (runs.markRead(runId, user.userId(), Instant.now()) == 0) ? ResponseEntity.notFound().build()
				: ResponseEntity.noContent().build();
	}

}
