package com.claudeduet.connectors.gmail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.EvidenceRecord;
import com.claudeduet.connectors.GoogleCalls;
import com.claudeduet.connectors.GoogleCalls.Session;
import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.security.GoogleConnectionService;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Reads the mail of the connected user, without Spam and Trash. It cannot send, change or delete anything. */
@Component
public class GmailConnector {

	public static final int MAX_RESULTS = 20;

	private static final String ME = "me";

	private final GoogleCalls calls;

	private final Gmail gmail;

	public GmailConnector(GoogleCalls calls, @Value("${app.google.gmail-url}") String url) {
		this.calls = calls;
		this.gmail = new Gmail.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(), null).setRootUrl(url)
			.setApplicationName("claude-duet-lite")
			.build();
	}

	/** Newest first. The excerpt is Gmail's own short preview; {@link #get} has the text of the message. */
	public ReadResult search(UUID userId, GmailQuery query, int maxResults) {
		if (maxResults < 1 || maxResults > MAX_RESULTS) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL,
					"max_results must be 1 to " + MAX_RESULTS);
		}
		return read(userId, session -> {
			ListMessagesResponse found = session.send(gmail.users()
				.messages()
				.list(ME)
				.setQ(query.text())
				.setMaxResults((long) maxResults)
				.setFields("messages/id,nextPageToken"));
			List<EvidenceRecord> records = new ArrayList<>();
			List<Message> messages = (found.getMessages() != null) ? found.getMessages() : List.of();
			for (Message entry : messages.stream().limit(maxResults).toList()) {
				try {
					Message message = session.send(gmail.users()
						.messages()
						.get(ME, entry.getId())
						.setFormat("metadata")
						.setMetadataHeaders(List.of("From", "Subject")));
					if (readable(message)) {
						records.add(record(message, preview(message)));
					}
				}
				catch (ConnectorException ex) {
					// Deleted between the two requests: it no longer matches
					if (ex.getCode() != Code.NOT_FOUND) {
						throw ex;
					}
				}
			}
			return ReadResult.of(records, found.getNextPageToken() != null || messages.size() > maxResults);
		});
	}

	public ReadResult get(UUID userId, String messageId) {
		if (messageId == null || !messageId.matches("[A-Za-z0-9_-]{1,64}")) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL,
					"message_id must be an ID from a search result, without the part gmail:");
		}
		return read(userId, session -> {
			Message message = session.send(gmail.users().messages().get(ME, messageId).setFormat("full"));
			if (!readable(message)) {
				throw new ConnectorException(Code.NOT_FOUND, SourceType.GMAIL, "Gmail has no such entry");
			}
			String text = MessageText.of(message.getPayload());
			String found = !text.isBlank() ? text : preview(message);
			return ReadResult.of(List.of(record(message, found).opened(found)), false);
		});
	}

	/** One read of several requests. */
	private interface Reader {

		ReadResult read(Session session) throws IOException;

	}

	private ReadResult read(UUID userId, Reader reader) {
		return calls.read(userId, SourceType.GMAIL, GoogleConnectionService.GMAIL_SCOPE, session -> {
			try {
				return reader.read(session);
			}
			catch (IOException ex) {
				// Building a request does not use the network, so this is a mistake in the program
				throw new UncheckedIOException(ex);
			}
		});
	}

	/** The search leaves these out already. The labels are checked again, because they can change meanwhile. */
	private static boolean readable(Message message) {
		return labels(message).stream().noneMatch(List.of("SPAM", "TRASH")::contains);
	}

	private static List<String> labels(Message message) {
		return (message.getLabelIds() != null) ? message.getLabelIds() : List.of();
	}

	private static EvidenceRecord record(Message message, String excerpt) {
		Map<String, String> found = new LinkedHashMap<>();
		found.put("sender", header(message.getPayload(), "From"));
		found.put("subject", header(message.getPayload(), "Subject"));
		found.put("date", (message.getInternalDate() != null)
				? Instant.ofEpochMilli(message.getInternalDate()).toString() : "");
		found.put("excerpt", excerpt);
		found.replaceAll((name, value) -> EvidenceRecord.cut(value));
		List<String> missing = found.keySet().stream().filter(name -> found.get(name).isEmpty()).toList();
		found.keySet().removeAll(missing);
		String text = found.containsKey("excerpt") ? found.remove("excerpt") : "";
		Map<String, Object> metadata = new LinkedHashMap<>(found);
		metadata.put("unread", labels(message).contains("UNREAD"));
		return EvidenceRecord.of(SourceType.GMAIL, message.getId(), text, metadata, missing);
	}

	/** Gmail returns its preview with HTML signs such as &amp;#39; in it. */
	private static String preview(Message message) {
		return (message.getSnippet() != null) ? HtmlUtils.htmlUnescape(message.getSnippet()) : "";
	}

	/** Empty when the header is missing. */
	static String header(MessagePart part, String name) {
		if (part == null || part.getHeaders() == null) {
			return "";
		}
		return part.getHeaders()
			.stream()
			.filter(header -> name.equalsIgnoreCase(header.getName()) && header.getValue() != null)
			.findFirst()
			.map(header -> header.getValue())
			.orElse("");
	}

}
