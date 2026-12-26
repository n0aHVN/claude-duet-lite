package com.claudeduet.mcp;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

/** The tools that an agent may use, with the reason why and the risk. The list is code, so that no data can change it. */
@Component
public class ToolPolicy {

	public enum Risk {

		LOW, MEDIUM, HIGH

	}

	public record Rule(String tool, String reason, Risk risk) {
	}

	private final List<Rule> rules = List.of(
			new Rule(ToolDefinitions.GMAIL_SEARCH, "find the email that a question is about; shows private previews with text of"
					+ " strangers", Risk.MEDIUM),
			new Rule(ToolDefinitions.GMAIL_GET, "read the text that a preview cuts off; the most text written by strangers",
					Risk.HIGH),
			new Rule(ToolDefinitions.CALENDAR_LIST, "find a meeting and its times; shows private details with text of"
					+ " strangers", Risk.MEDIUM));

	/** Empty when the tool is not on the list, so nobody may use it. */
	public Optional<Rule> find(String tool) {
		return rules.stream().filter(rule -> rule.tool().equals(tool)).findFirst();
	}

}
