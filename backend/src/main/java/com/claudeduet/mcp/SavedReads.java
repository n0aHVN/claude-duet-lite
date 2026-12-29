package com.claudeduet.mcp;

import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** What the reads of a run found before. Every read goes through it after the permission check. */
@FunctionalInterface
public interface SavedReads {

	/**
	 * Does the read. When the run did it before, the result holds what it held then, as far as it still exists.
	 * @param scope the part of the run that reads, or an empty text
	 */
	ToolResult read(UUID runId, String scope, String tool, Map<String, Object> arguments, Supplier<ToolResult> read);

}
