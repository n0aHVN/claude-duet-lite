package com.claudeduet.routing;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

/** The known, repeatable tasks. Only code adds an entry; a request or a model answer cannot. */
@Component
public class WorkflowRegistry {

	/** Answers one email. Nothing is sent before the user approves the card. */
	public static final String EMAIL_REPLY = "email-reply";

	/** Writes to an address that the user typed. Nothing is sent before the user approves the card. */
	public static final String NEW_EMAIL = "new-email";

	/** Prepares a calendar event from one email. Nothing is created before the user approves the card. */
	public static final String EMAIL_EVENT = "email-event";

	/** Prepares events that the user describes in the chat. Nothing is created before the user approves the card. */
	public static final String OWN_EVENT = "own-event";

	/** Looks for new email. Started only by a signal of Gmail. */
	public static final String EMAIL_CHECK = "email-check";

	/** Tells the user about the emails that are not urgent. Started only by the timer. */
	public static final String EMAIL_DIGEST = "email-digest";

	/**
	 * {@code skill} names the written procedure that the workflow follows, as far as its capabilities go. Null when its own
	 * prompt says everything.
	 */
	public record Workflow(String name, String description, Set<Capability> capabilities, String skill) {
	}

	/** Never offered to the model, and never selected for a request. */
	private static final List<Workflow> WITHOUT_REQUEST = List.of(
			new Workflow(EMAIL_CHECK, "finds new email and reports what is urgent", Set.of(Capability.GMAIL), "morning-brief"),
			new Workflow(EMAIL_DIGEST, "reports the other new emails once an hour", Set.of(Capability.GMAIL), null));

	private final List<Workflow> workflows;

	public WorkflowRegistry() {
		this(List.of(new Workflow("daily-brief",
				"summary of the user's day from today's events and recent emails, with conflicts and next actions",
				Set.of(Capability.GMAIL, Capability.CALENDAR), "morning-brief"),
				new Workflow("urgent-emails",
						"which recent emails are urgent, important or need the user, ranked with a reason; not for one certain email",
						Set.of(Capability.GMAIL), "morning-brief"),
				new Workflow(EMAIL_REPLY, "an answer to one email that the user received, shown on a card before it is sent",
						Set.of(Capability.GMAIL), null),
				new Workflow(NEW_EMAIL,
						"a new email to one person that answers no received email, shown on a card before it is sent; reads nothing",
						Set.of(), null),
				new Workflow(EMAIL_EVENT,
						"a calendar event for a meeting that an email is about, shown on a card before it is created; not for an event that"
								+ " the user describes without an email",
						Set.of(Capability.GMAIL, Capability.CALENDAR), null),
				new Workflow(OWN_EVENT,
						"new calendar events that the user describes in the chat without naming an email, shown on a card before they are"
								+ " created, and corrections of this card",
						Set.of(Capability.GMAIL, Capability.CALENDAR), null)));
	}

	WorkflowRegistry(List<Workflow> workflows) {
		this.workflows = List.copyOf(workflows);
	}

	/** What a request can lead to. */
	public List<Workflow> all() {
		return workflows;
	}

	public List<Workflow> withoutRequest() {
		return WITHOUT_REQUEST;
	}

	/** Among those that a request can lead to. */
	public Optional<Workflow> find(String name) {
		return workflows.stream().filter(workflow -> workflow.name().equals(name)).findFirst();
	}

}
