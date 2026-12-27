package com.claudeduet.skills;

import java.util.List;

/**
 * What the app knows about a Skill without loading its text. {@code requiredTools} informs only; permissions are
 * checked elsewhere for every tool call.
 */
public record Skill(String name, String description, String version, String owner, String scope,
		List<String> requiredTools) {

	/** Text that was loaded from a Skill. */
	public record Text(String content) {

		public int lines() {
			return (int) content.lines().count();
		}

	}

}
