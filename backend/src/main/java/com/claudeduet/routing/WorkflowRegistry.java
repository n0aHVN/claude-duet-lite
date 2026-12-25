package com.claudeduet.routing;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

/** The known, repeatable tasks. Only code adds an entry; a request or a model answer cannot. */
@Component
public class WorkflowRegistry {

	/** {@code skill} names the written procedure that the workflow follows. */
	public record Workflow(String name, String description, Set<Capability> capabilities, String skill) {
	}

	private final List<Workflow> workflows;

	public WorkflowRegistry() {
		this(List.of(new Workflow("daily-brief",
				"summary of the user's day from today's events and recent emails, with conflicts and next actions",
				Set.of(Capability.GMAIL, Capability.CALENDAR), "morning-brief")));
	}

	WorkflowRegistry(List<Workflow> workflows) {
		this.workflows = List.copyOf(workflows);
	}

	public List<Workflow> all() {
		return workflows;
	}

	public Optional<Workflow> find(String name) {
		return workflows.stream().filter(workflow -> workflow.name().equals(name)).findFirst();
	}

}
