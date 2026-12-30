package com.claudeduet.approval;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.claudeduet.mcp.ToolDefinitions;

/** Binds an approval to one user, one run, one tool and the exact content of the email or the events. */
public final class Fingerprint {

	private Fingerprint() {
	}

	/** {@code messageId} is the answered email, null for a new email. */
	public static String of(UUID userId, UUID runId, String tool, String messageId, String recipient, String subject,
			String text) {
		return of(userId.toString(), runId.toString(), tool, (messageId != null) ? messageId : "", recipient, subject, text);
	}

	/** One event of a card. {@code messageId} is null when it comes from no email. {@code start} and {@code end} are local times of {@code zone}, such as 2026-12-31T10:00. */
	public static String ofEvent(UUID userId, UUID runId, String tool, int position, String messageId, String title,
			String start, String end, String zone, String location, String description) {
		return of(userId.toString(), runId.toString(), tool, String.valueOf(position),
				(messageId != null) ? messageId : "", title, start, end, zone, location,
				description);
	}

	/** A new time for the event {@code eventId} while it still has this version. */
	public static String ofMove(UUID userId, UUID runId, int position, String messageId, String eventId, String version,
			String start, String end, String zone) {
		return of(userId.toString(), runId.toString(), ToolDefinitions.CALENDAR_MOVE, String.valueOf(position),
				(messageId != null) ? messageId : "", eventId, version, start, end, zone);
	}

	/** The whole card: the fingerprints of its ticked events, in their order. */
	public static String ofCard(UUID userId, UUID runId, List<String> events) {
		return of(Stream.concat(Stream.of(userId.toString(), runId.toString()), events.stream()).toArray(String[]::new));
	}

	private static String of(String... parts) {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
		for (String part : parts) {
			byte[] bytes = part.getBytes(StandardCharsets.UTF_8);
			// With the length, so that a character cannot move from one part to the next unseen
			digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
			digest.update(bytes);
		}
		return HexFormat.of().formatHex(digest.digest());
	}

}
