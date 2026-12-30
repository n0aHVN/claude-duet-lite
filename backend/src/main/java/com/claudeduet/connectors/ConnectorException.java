package com.claudeduet.connectors;

/**
 * A failed call. The message can be shown to the user and the model: it never contains a token, a search text or
 * content. For the same reason there is no cause, because Google's errors repeat the address with the search text.
 */
public class ConnectorException extends RuntimeException {

	/** Meanings: specs/001-connectors-mcp/contracts/mcp-tools.md */
	public enum Code {

		INVALID_TOOL, INVALID_ARGUMENTS, PERMISSION_DENIED, NOT_FOUND, CONNECTOR_UNAVAILABLE,
		/** A change was sent, but nobody knows whether it happened. */
		RESULT_UNKNOWN,
		/** Nothing was changed, because the entry is no longer as it was when the user saw it. */
		CHANGED_MEANWHILE

	}

	private final Code code;

	private final SourceType source;

	/** {@code source} is null when the failure belongs to no source. */
	public ConnectorException(Code code, SourceType source, String message) {
		super(message);
		this.code = code;
		this.source = source;
	}

	/** The user is not connected, or did not allow this source. */
	public static ConnectorException notAllowed(SourceType source) {
		return new ConnectorException(Code.PERMISSION_DENIED, source,
				source.label() + " may not be read. Sign in with Google again and allow the access");
	}

	/** The user is not connected, or did not allow to send or to create events. */
	public static ConnectorException changeNotAllowed(SourceType source) {
		return new ConnectorException(Code.PERMISSION_DENIED, source,
				((source == SourceType.GMAIL) ? "Sending" : "Creating events") + " is not allowed. Sign in with Google again and allow it");
	}

	public Code getCode() {
		return code;
	}

	public SourceType getSource() {
		return source;
	}

	/** Whether the same call may work later. The connector has already used its own retries. */
	public boolean isRetryable() {
		return code == Code.CONNECTOR_UNAVAILABLE;
	}

}
