package com.claudeduet.connectors.gmail;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;

/** Builds the plain text email that is sent. Nothing in a value can add a header, a recipient or an attachment. */
public final class OutgoingMessage {

	/** Finds the email again after an unclear answer. Its value is the ID of the approval. */
	static final String MARK = "X-Claude-Duet-Approval";

	/** The name can be empty. */
	public record Address(String name, String address) {
	}

	private static final Pattern FORM = Pattern
		.compile("[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+");

	private static final Pattern WITH_NAME = Pattern.compile("(.*)<([^<>\\s]+)>");

	private static final Pattern QUOTED = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");

	private static final Pattern MESSAGE_ID = Pattern.compile("<[\\x21-\\x3B\\x3D\\x3F-\\x7E]{1,250}>");

	/** An encoded word may have 75 characters. This many bytes always fit. */
	private static final int WORD_BYTES = 45;

	private static final int MOST_REFERENCES = 10;

	private OutgoingMessage() {
	}

	/** The one address in the header of an email. Empty when there is none, more than one, or one that we do not write to. */
	public static Optional<Address> address(String header) {
		String value = (header != null) ? header.strip() : "";
		Matcher named = WITH_NAME.matcher(value);
		String name = named.matches() ? named.group(1).strip() : "";
		String address = named.matches() ? named.group(2) : value;
		boolean single = QUOTED.matcher(name).replaceAll("").chars().noneMatch(sign -> "<>,;".indexOf(sign) >= 0);
		if (!single || !isAddress(address)) {
			return Optional.empty();
		}
		if (name.length() > 1 && name.startsWith("\"") && name.endsWith("\"")) {
			name = name.substring(1, name.length() - 1).replaceAll("\\\\(.)", "$1").strip();
		}
		return Optional.of(new Address(name, address));
	}

	/** One plain address in ASCII. */
	public static boolean isAddress(String text) {
		return text.length() >= 3 && text.length() <= 254 && FORM.matcher(text).matches();
	}

	/**
	 * {@code answeredId} and {@code references} are headers of the answered email; both are empty for a new email.
	 * @return the message as Gmail takes it
	 */
	static String raw(String to, String subject, String text, UUID approvalId, String answeredId, String references) {
		if (!isAddress(to)) {
			throw invalid("to is not one plain email address");
		}
		if (subject.isBlank() || subject.chars().anyMatch(Character::isISOControl)) {
			throw invalid("subject is empty or has a line break");
		}
		StringBuilder message = new StringBuilder();
		header(message, "To", to);
		header(message, "Subject", encoded(subject));
		// They come from a stranger: anything that is not an ID is left out
		List<String> answered = ids(answeredId);
		if (!answered.isEmpty()) {
			List<String> all = ids(references + " " + answered.getFirst());
			header(message, "In-Reply-To", answered.getFirst());
			header(message, "References",
					String.join("\r\n ", all.subList(Math.max(0, all.size() - MOST_REFERENCES), all.size())));
		}
		header(message, MARK, approvalId.toString());
		header(message, "MIME-Version", "1.0");
		header(message, "Content-Type", "text/plain; charset=UTF-8");
		header(message, "Content-Transfer-Encoding", "base64");
		message.append("\r\n")
			.append(Base64.getMimeEncoder().encodeToString(text.replaceAll("\\R", "\r\n").getBytes(StandardCharsets.UTF_8)))
			.append("\r\n");
		return Base64.getUrlEncoder().encodeToString(message.toString().getBytes(StandardCharsets.US_ASCII));
	}

	private static void header(StringBuilder message, String name, String value) {
		message.append(name).append(": ").append(value).append("\r\n");
	}

	private static List<String> ids(String header) {
		return MESSAGE_ID.matcher(header).results().map(found -> found.group()).distinct().toList();
	}

	/** Other than plain ASCII is written as encoded words (RFC 2047), never cutting a character in two. */
	private static String encoded(String value) {
		if (value.chars().allMatch(sign -> sign < 128) && !value.contains("=?")) {
			return value;
		}
		StringBuilder words = new StringBuilder();
		StringBuilder part = new StringBuilder();
		for (String sign : value.codePoints().mapToObj(Character::toString).toList()) {
			if ((part + sign).getBytes(StandardCharsets.UTF_8).length > WORD_BYTES) {
				words.append(word(part)).append("\r\n ");
				part.setLength(0);
			}
			part.append(sign);
		}
		return words.append(word(part)).toString();
	}

	private static String word(StringBuilder part) {
		return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(part.toString().getBytes(StandardCharsets.UTF_8)) + "?=";
	}

	private static ConnectorException invalid(String message) {
		return new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL, message);
	}

}
