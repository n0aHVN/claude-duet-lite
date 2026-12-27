package com.claudeduet.mcp;

import java.util.List;
import java.util.Optional;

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

	public record Rule(String tool, Permission permission, String reason, Risk risk) {
	}

	private final List<Rule> rules = List.of(
			new Rule(ToolDefinitions.GMAIL_SEARCH, Permission.ALLOW,
					"find the email that a question is about; shows private previews with text of strangers", Risk.MEDIUM),
			new Rule(ToolDefinitions.GMAIL_GET, Permission.ALLOW,
					"read the text that a preview cuts off; the most text written by strangers", Risk.HIGH),
			new Rule(ToolDefinitions.CALENDAR_LIST, Permission.ALLOW,
					"find a meeting and its times; shows private details with text of strangers", Risk.MEDIUM));

	/** Empty when the tool is not on the list, so it is forbidden. */
	public Optional<Rule> find(String tool) {
		return rules.stream().filter(rule -> rule.tool().equals(tool)).findFirst();
	}

	/** Tools that run without asking the user. */
	public List<String> allowed() {
		return rules.stream().filter(rule -> rule.permission() == Permission.ALLOW).map(Rule::tool).toList();
	}

}
