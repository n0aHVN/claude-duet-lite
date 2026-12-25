package com.claudeduet.routing;

import java.util.List;

import com.claudeduet.persistence.RoutePattern;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** What a request needs, as described by the model. It is input for the policy engine, never a decision. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RequestAnalysis(Intent intent, List<String> requiredCapabilities, List<Subtask> subtasks,
		String knownWorkflow, boolean requiresDynamicExecution, int separateRequests, String question,
		RoutePattern recommendedPattern, double confidence) {

	/** Value of {@code knownWorkflow} and {@code question} when there is none. */
	public static final String NONE = "none";

	public enum Intent {

		DAILY_BRIEF, MEETING_INVESTIGATION, MULTI_SOURCE_REVIEW, LOOKUP, NOT_SUPPORTED, UNCLEAR

	}

	/** {@code independent} means that it needs no result of another subtask. */
	public record Subtask(String name, String capability, boolean independent) {
	}

}
