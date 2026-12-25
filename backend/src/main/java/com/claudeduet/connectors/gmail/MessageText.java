package com.claudeduet.connectors.gmail;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.claudeduet.connectors.HtmlText;
import com.google.api.services.gmail.model.MessagePart;

/** Finds the readable text of an email. Attachments are never read. */
final class MessageText {

	/** Parts inside parts, so a prepared email cannot use up the stack. */
	private static final int MAX_DEPTH = 20;

	private static final Pattern CHARSET = Pattern.compile("charset=\"?([\\w.:-]+)", Pattern.CASE_INSENSITIVE);

	private MessageText() {
	}

	/** Prefers plain text over HTML. Empty when there is neither. */
	static String of(MessagePart message) {
		String plain = find(message, "text/plain", 0);
		return !plain.isBlank() ? plain : HtmlText.read(find(message, "text/html", 0));
	}

	private static String find(MessagePart part, String type, int depth) {
		if (part == null || depth > MAX_DEPTH || (part.getFilename() != null && !part.getFilename().isEmpty())) {
			return "";
		}
		if (type.equalsIgnoreCase(part.getMimeType()) && part.getBody() != null && part.getBody().getData() != null) {
			return decode(part.getBody().decodeData(), charset(part));
		}
		for (MessagePart child : (part.getParts() != null) ? part.getParts() : List.<MessagePart>of()) {
			String text = find(child, type, depth + 1);
			if (!text.isBlank()) {
				return text;
			}
		}
		return "";
	}

	/** Most emails are UTF-8. The named character set is used only when the bytes are not. */
	private static String decode(byte[] bytes, Charset named) {
		try {
			return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
		}
		catch (CharacterCodingException ex) {
			return new String(bytes, named);
		}
	}

	private static Charset charset(MessagePart part) {
		Matcher matcher = CHARSET.matcher(GmailConnector.header(part, "Content-Type"));
		try {
			return matcher.find() ? Charset.forName(matcher.group(1)) : StandardCharsets.UTF_8;
		}
		catch (IllegalArgumentException ex) {
			return StandardCharsets.UTF_8;
		}
	}

}
