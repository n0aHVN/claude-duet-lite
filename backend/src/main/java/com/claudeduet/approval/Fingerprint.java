package com.claudeduet.approval;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/** Binds an approval to one user, one run, one tool and the exact content of the email. */
public final class Fingerprint {

	private Fingerprint() {
	}

	/** {@code messageId} is the answered email, null for a new email. */
	public static String of(UUID userId, UUID runId, String tool, String messageId, String recipient, String subject,
			String text) {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
		for (String part : new String[] { userId.toString(), runId.toString(), tool, (messageId != null) ? messageId : "",
				recipient, subject, text }) {
			byte[] bytes = part.getBytes(StandardCharsets.UTF_8);
			// With the length, so that a character cannot move from one part to the next unseen
			digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
			digest.update(bytes);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

}
