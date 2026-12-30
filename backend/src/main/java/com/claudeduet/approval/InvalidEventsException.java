package com.claudeduet.approval;

import java.util.List;

import com.claudeduet.approval.EventRules.Problem;

/** The events of a card cannot be created like this. The card still waits. */
public class InvalidEventsException extends RuntimeException {

	/** {@code position} is null when the problem belongs to no single event. */
	public record EventProblem(Integer position, Problem code) {
	}

	private final List<EventProblem> problems;

	InvalidEventsException(List<EventProblem> problems) {
		super("INVALID_EVENTS");
		this.problems = List.copyOf(problems);
	}

	public List<EventProblem> getProblems() {
		return problems;
	}

}
