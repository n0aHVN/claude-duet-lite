package com.claudeduet.conversation;

import com.claudeduet.persistence.Evidence;

/**
 * An email or event that an earlier reply named. The model sees {@code label} and {@code line}, never an ID of Google.
 */
public record KnownItem(String label, Evidence evidence, String line) {

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "KnownItem[" + label + "]";
	}

}
