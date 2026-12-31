package com.claudeduet.mcp;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * Decides before every action: allowed, needs approval, or forbidden because it is not on the list. The list is code, so
 * that no data and no model can change it.
 */
@Component
public class ToolPolicy {

	public enum Permission {

		ALLOW,
		/** Only after the user has approved the exact action. */
		ASK

	}

	public enum Risk {

		LOW, MEDIUM, HIGH

	}

	/** Who asks for a tool. Each caller may use only its own tools. */
	public enum Caller {

		/** Everything that is not a worker: lookups, workflows and the single agent. They can only read. */
		APP("", Set.of(ToolDefinitions.GMAIL_SEARCH, ToolDefinitions.GMAIL_GET, ToolDefinitions.CALENDAR_LIST)),
		EMAIL_WORKER("email", Set.of(ToolDefinitions.GMAIL_SEARCH, ToolDefinitions.GMAIL_GET)),
		CALENDAR_WORKER("calendar", Set.of(ToolDefinitions.CALENDAR_LIST)),
		/** The email watch, which runs without a request. Its code calls the tools; no model sees them. */
		WATCH("watch", Set.of(ToolDefinitions.GMAIL_SEARCH, ToolDefinitions.GMAIL_GET)),
		/** Everything about a card: its checks, and the step after the user has pressed a button. No model speaks for it or sees its tools. */
		APPROVAL("approval", Set.of(ToolDefinitions.GMAIL_SEND_REPLY, ToolDefinitions.GMAIL_SEND_NEW, ToolDefinitions.GMAIL_FIND_SENT,
				ToolDefinitions.CALENDAR_CREATE, ToolDefinitions.CALENDAR_MOVE, ToolDefinitions.CALENDAR_FIND,
				ToolDefinitions.CALENDAR_SEARCH, ToolDefinitions.CALENDAR_LIST));

		private final String scope;

		private final Set<String> tools;

		Caller(String scope, Set<String> tools) {
			this.scope = scope;
			this.tools = tools;
		}

		/** Keeps the saved steps of the workers of one run apart. Empty for the app. */
		public String scope() {
			return scope;
		}

		boolean may(String tool) {
			return tools.contains(tool);
		}

	}

	public record Rule(String tool, Permission permission, String reason, Risk risk) {
	}

	private final List<Rule> rules = List.of(
			new Rule(ToolDefinitions.GMAIL_SEARCH, Permission.ALLOW,
					"find the email that a question is about; shows private previews with text of strangers", Risk.MEDIUM),
			new Rule(ToolDefinitions.GMAIL_GET, Permission.ALLOW,
					"read the text that a preview cuts off; the most text written by strangers", Risk.HIGH),
			new Rule(ToolDefinitions.CALENDAR_LIST, Permission.ALLOW,
					"find a meeting and its times; shows private details with text of strangers", Risk.MEDIUM),
			new Rule(ToolDefinitions.GMAIL_SEND_REPLY, Permission.ASK,
					"answer the sender of one email with the text that the user approved; cannot be taken back", Risk.HIGH),
			new Rule(ToolDefinitions.GMAIL_SEND_NEW, Permission.ASK,
					"write to one address that the user typed, with the text that the user approved; cannot be taken back", Risk.HIGH),
			new Rule(ToolDefinitions.GMAIL_FIND_SENT, Permission.ALLOW,
					"find out after an unclear answer whether an approved email was sent; reads only our own mark", Risk.LOW),
			new Rule(ToolDefinitions.CALENDAR_CREATE, Permission.ASK,
					"add one event with the values that the user approved; without guests, and the user can delete it", Risk.MEDIUM),
			new Rule(ToolDefinitions.CALENDAR_MOVE, Permission.ASK,
					"give one event of the user without guests the time that the user approved; only while it is as on the card",
					Risk.MEDIUM),
			new Rule(ToolDefinitions.CALENDAR_FIND, Permission.ALLOW,
					"read whether one event exists, its time and whether it may be moved; no title and no names", Risk.LOW),
			new Rule(ToolDefinitions.CALENDAR_SEARCH, Permission.ALLOW,
					"find the event that an email moves; shows private details with text of strangers, but to no model", Risk.MEDIUM));

	/** Empty when the tool is not on the list, so it is forbidden. */
	public Optional<Rule> find(String tool) {
		return rules.stream().filter(rule -> rule.tool().equals(tool)).findFirst();
	}

	/** Also empty when the tool belongs to another caller. */
	public Optional<Rule> find(Caller caller, String tool) {
		return find(tool).filter(rule -> caller.may(tool));
	}

	/** Tools that run without asking the user. */
	public List<String> allowed() {
		return allowed(Caller.APP);
	}

	public List<String> allowed(Caller caller) {
		return rules.stream()
			.filter(rule -> rule.permission() == Permission.ALLOW && caller.may(rule.tool()))
			.map(Rule::tool)
			.toList();
	}

}
