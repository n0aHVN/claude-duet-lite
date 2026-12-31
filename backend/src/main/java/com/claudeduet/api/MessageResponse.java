package com.claudeduet.api;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.claudeduet.approval.Card;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.routing.RunService.Result;

/**
 * One message of the chat with its reply. {@code request} is null for a message that the app wrote itself, and only such a
 * message can be {@code unread}. {@code reply}, {@code status} and {@code stopReason} are null while there is no reply.
 * {@code canContinue} is true for the newest interrupted message, as long as {@link RunController} can continue it.
 * {@code workers} is empty except for a review. {@code card} is null unless the message led to an email or events.
 */
record MessageResponse(UUID runId, String request, String reply, Run.Status status, String stopReason, RouteResponse route,
		List<SourceResponse> sources, List<WorkerResponse> workers, CardResponse card, boolean canContinue, Instant sentAt,
		boolean unread) {

	record RouteResponse(RoutePattern selectedPattern, String workflow, String reason) {
	}

	static MessageResponse of(Result result, List<WorkerResponse> workers, Card card, boolean canContinue, ZoneId zone) {
		Run run = result.run();
		RouteDecision route = result.route();
		return new MessageResponse(run.getId(), run.getRequest(), run.getReply(), run.getStatus(), run.getStopReason(),
				(route == null) ? null : new RouteResponse(route.getSelectedPattern(), route.getWorkflow(), route.getReason()),
				SourceResponse.of(run, result.sources(), zone), workers, CardResponse.of(card, run, result.sources(), zone),
				canContinue, run.getSentAt(), run.isUnread());
	}

}
