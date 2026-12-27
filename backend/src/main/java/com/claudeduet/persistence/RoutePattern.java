package com.claudeduet.persistence;

/** How a request can be handled. */
public enum RoutePattern {

	WORKFLOW, SINGLE_AGENT, MULTI_AGENT, DIRECT_TOOL, ANSWER_FROM_CONTEXT, CLARIFY, DENY

}
