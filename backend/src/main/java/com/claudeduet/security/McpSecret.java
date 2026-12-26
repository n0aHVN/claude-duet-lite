package com.claudeduet.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

import org.springframework.stereotype.Component;

/**
 * Proves that a call to the MCP server comes from this backend. Other programs on this PC can reach the port. The secret
 * is new at every start and exists only in memory.
 */
@Component
public class McpSecret {

	/** Where the MCP server answers. */
	public static final String PATH = "/mcp";

	private final String header;

	public McpSecret() {
		byte[] secret = new byte[32];
		new SecureRandom().nextBytes(secret);
		this.header = "Bearer " + HexFormat.of().formatHex(secret);
	}

	/** The value of the {@code Authorization} header. */
	public String header() {
		return header;
	}

	/** {@code received} can be null. Takes the same time for every wrong value. */
	public boolean matches(String received) {
		return received != null && MessageDigest.isEqual(header.getBytes(StandardCharsets.UTF_8),
				received.getBytes(StandardCharsets.UTF_8));
	}

	@Override
	public String toString() {
		return "McpSecret[]";
	}

}
