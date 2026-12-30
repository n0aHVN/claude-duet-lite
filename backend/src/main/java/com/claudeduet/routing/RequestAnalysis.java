package com.claudeduet.routing;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.persistence.RoutePattern;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * What a request needs, as described by the model. It is input for the policy engine, never a decision.
 * {@code refersTo} holds labels of known emails or events, {@code details} what the request asks about them.
 * {@code vagueReference} means that it only points at one, such as "that email", without saying which.
 * {@code presentState} means that it asks how things are now, {@code sourceClear} that it shows where to look.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RequestAnalysis(Relation relation, boolean vagueReference, List<String> refersTo, List<Detail> details,
		boolean presentState, boolean sourceClear, Intent intent, List<String> requiredCapabilities, List<Subtask> subtasks,
		String knownWorkflow, boolean requiresDynamicExecution, int separateRequests, String question,
		RoutePattern recommendedPattern, double confidence) {

	/** Value of {@code knownWorkflow} and {@code question} when there is none. */
	public static final String NONE = "none";

	/**
	 * The known items that the request means. A model tends to pick one when the request only points at "that email", so then
	 * every item of this kind in the last reply counts, and the policy engine asks which one.
	 */
	public List<KnownItem> named(ConversationContext context) {
		List<KnownItem> named = context.find(refersTo);
		if (!vagueReference || named.isEmpty()) {
			return named;
		}
		Set<SourceType> kinds = named.stream().map(item -> item.evidence().getSourceType()).collect(Collectors.toSet());
		List<KnownItem> candidates = context.lastItems()
			.stream()
			.filter(item -> kinds.contains(item.evidence().getSourceType()))
			.toList();
		return (candidates.size() > 1) ? candidates : named;
	}

	/** How a message belongs to the conversation before it. */
	public enum Relation {

		NEW, ANSWER, FOLLOW_UP

	}

	/** The first three belong to an email, the next three to an event. {@code CONTENT} is everything that is not saved. */
	public enum Detail {

		SENDER, SUBJECT, TIME, TITLE, START, END, CONTENT

	}

	public enum Intent {

		DAILY_BRIEF, MEETING_INVESTIGATION, MULTI_SOURCE_REVIEW, LOOKUP, EMAIL_REPLY, NEW_EMAIL, EMAIL_EVENT, OWN_EVENT,
		NOT_SUPPORTED, UNCLEAR

	}

	/** {@code independent} means that it needs no result of another subtask. */
	public record Subtask(String name, String capability, boolean independent) {
	}

}
