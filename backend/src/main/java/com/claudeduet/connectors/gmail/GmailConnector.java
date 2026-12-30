package com.claudeduet.connectors.gmail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.EvidenceRecord;
import com.claudeduet.connectors.GoogleCalls;
import com.claudeduet.connectors.GoogleCalls.Session;
import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.KeptEmails.Email;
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

/**
 * Reads the mail of the connected user, without Spam and Trash, and sends an approved reply. It cannot change or delete
 * anything in Gmail. What it has read is kept in {@link KeptEmails}, so that the same email is not loaded twice. Gmail always says which emails
 * match a search and whether an email still exists.
 */
@Component
public class GmailConnector {

	public static final int MAX_RESULTS = 20;

	private static final int MOST_SENT = 10;

	private static final String ME = "me";

	private final GoogleCalls calls;

	private final KeptEmails kept;

	private final Gmail gmail;

	public GmailConnector(GoogleCalls calls, KeptEmails kept, @Value("${app.google.gmail-url}") String url) {
		this.calls = calls;
		this.kept = kept;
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
		List<Email> loaded = new ArrayList<>();
		ReadResult result = read(userId, session -> {
			ListMessagesResponse found = session.send(list(query.text(), maxResults));
			List<String> ids = ids(found).stream().limit(maxResults).toList();
			Map<String, Email> known = kept.find(userId, ids);
			// Whether an email is unread changes, so it is asked anew for the known ones
			Set<String> unread = known.isEmpty() ? Set.of()
					: Set.copyOf(query.unreadOnly() ? ids : ids(session.send(list(query.text() + " is:unread", maxResults))));
			List<EvidenceRecord> records = new ArrayList<>();
			for (String id : ids) {
				if (known.containsKey(id)) {
					records.add(record(known.get(id), known.get(id).preview(), unread.contains(id)));
					continue;
				}
				try {
					Message message = session.send(headers(id, List.of("From", "Subject")));
					if (readable(message)) {
						Email email = email(message);
						loaded.add(email);
						records.add(record(email, email.preview(), unread(message)));
					}
				}
				catch (ConnectorException ex) {
					// Deleted between the two requests: it no longer matches
					if (ex.getCode() != Code.NOT_FOUND) {
						throw ex;
					}
				}
			}
			return ReadResult.of(records, found.getNextPageToken() != null || ids(found).size() > maxResults);
		});
		loaded.forEach(email -> kept.keep(userId, email));
		return result;
	}

	private Gmail.Users.Messages.List list(String query, int maxResults) throws IOException {
		return gmail.users()
			.messages()
			.list(ME)
			.setQ(query)
			.setMaxResults((long) maxResults)
			.setFields("messages/id,nextPageToken");
	}

	private static List<String> ids(ListMessagesResponse found) {
		return (found.getMessages() != null) ? found.getMessages().stream().map(Message::getId).toList() : List.of();
	}

	public ReadResult get(UUID userId, String messageId) {
		if (messageId == null || !messageId.matches("[A-Za-z0-9_-]{1,64}")) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.GMAIL,
					"message_id must be an ID from a search result, without the part gmail:");
		}
		List<Email> loaded = new ArrayList<>();
		ReadResult result;
		try {
			result = read(userId, session -> {
				Email known = kept.find(userId, List.of(messageId)).get(messageId);
				boolean open = known != null && known.text() != null;
				Message message = session.send(gmail.users()
					.messages()
					.get(ME, messageId)
					.setFormat(open ? "minimal" : "full"));
				if (!readable(message)) {
					throw new ConnectorException(Code.NOT_FOUND, SourceType.GMAIL, "Gmail has no such entry");
				}
				Email email = open ? known : opened(message);
				if (!open) {
					loaded.add(email);
				}
				return ReadResult.of(List.of(record(email, email.text(), unread(message)).opened(email.text(),
						email.textCut())), false);
			});
		}
		catch (ConnectorException ex) {
			if (ex.getCode() == Code.NOT_FOUND) {
				kept.delete(userId, messageId);
			}
			throw ex;
		}
		loaded.forEach(email -> kept.keep(userId, email));
		return result;
	}

	/**
	 * Answers the sender of one email, once. The email is read again just before, so that the reply can only go to its
	 * sender.
	 * @return the Gmail ID of the sent email
	 */
	public String sendReply(UUID userId, String messageId, String threadId, String to, String subject, String text,
			UUID approvalId) {
		return calls.change(userId, SourceType.GMAIL,
				Set.of(GoogleConnectionService.GMAIL_SEND_SCOPE, GoogleConnectionService.GMAIL_SCOPE), session -> {
					try {
						Message answered = session.send(headers(messageId, List.of("From", "Message-ID", "References")));
						boolean toItsSender = OutgoingMessage.address(header(answered.getPayload(), "From"))
							.filter(sender -> sender.address().equalsIgnoreCase(to))
							.isPresent();
						if (!readable(answered) || !toItsSender || !threadId.equals(answered.getThreadId())) {
							throw new ConnectorException(Code.NOT_FOUND, SourceType.GMAIL,
									"The answered email is gone, or it is not from this address");
						}
						Message reply = new Message().setThreadId(threadId)
							.setRaw(OutgoingMessage.raw(to, subject, text, approvalId, header(answered.getPayload(), "Message-ID"),
									header(answered.getPayload(), "References")));
						return send(session, reply);
					}
					catch (IOException ex) {
						throw new UncheckedIOException(ex);
					}
				});
	}

	/**
	 * Sends a new email, once. The caller has checked that the user typed this address and approved the content.
	 * @return the Gmail ID of the sent email
	 */
	public String sendNew(UUID userId, String to, String subject, String text, UUID approvalId) {
		return calls.change(userId, SourceType.GMAIL,
				Set.of(GoogleConnectionService.GMAIL_SEND_SCOPE, GoogleConnectionService.GMAIL_SCOPE), session -> {
					try {
						return send(session, new Message().setRaw(OutgoingMessage.raw(to, subject, text, approvalId, "", "")));
					}
					catch (IOException ex) {
						throw new UncheckedIOException(ex);
					}
				});
	}

	/** The only place that sends. */
	private String send(Session session, Message message) throws IOException {
		return id(session.sendOnce(gmail.users().messages().send(ME, message).setFields("id")));
	}

	/** Gmail always names what it sent. Without a name the email has to be looked for. */
	private static String id(Message sent) {
		if (sent.getId() == null) {
			throw new ConnectorException(Code.RESULT_UNKNOWN, SourceType.GMAIL, "Gmail did not name the sent email");
		}
		return sent.getId();
	}

	/** The email with the mark of this approval, among the newest 10 that were sent since then. */
	public Optional<String> findSent(UUID userId, UUID approvalId, Instant since) {
		return calls.read(userId, SourceType.GMAIL, GoogleConnectionService.GMAIL_SCOPE, session -> {
			try {
				for (String id : ids(session.send(list("in:sent after:" + since.getEpochSecond(), MOST_SENT)))) {
					Message sent = session.send(headers(id, List.of(OutgoingMessage.MARK)));
					if (header(sent.getPayload(), OutgoingMessage.MARK).strip().equals(approvalId.toString())) {
						return Optional.of(id);
					}
				}
				return Optional.<String>empty();
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		});
	}

	private Gmail.Users.Messages.Get headers(String messageId, List<String> names) throws IOException {
		return gmail.users().messages().get(ME, messageId).setFormat("metadata").setMetadataHeaders(names);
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

	private static boolean unread(Message message) {
		return labels(message).contains("UNREAD");
	}

	private static Email email(Message message) {
		return new Email(message.getId(), message.getThreadId(), given(header(message.getPayload(), "From")),
				given(header(message.getPayload(), "Subject")),
				(message.getInternalDate() != null) ? Instant.ofEpochMilli(message.getInternalDate()) : null,
				EvidenceRecord.cut(preview(message)), null, false);
	}

	/** With its text, or its preview when it has no text that can be read. */
	private static Email opened(Message message) {
		Email email = email(message);
		String text = MessageText.of(message.getPayload());
		EvidenceRecord cut = record(email, "", false).opened(!text.isBlank() ? text : preview(message));
		return new Email(email.messageId(), email.threadId(), email.sender(), email.subject(), email.receivedAt(),
				email.preview(), cut.excerpt(), cut.truncated());
	}

	/** Shortened, or null when there is none. */
	private static String given(String value) {
		String cut = EvidenceRecord.cut(value);
		return cut.isEmpty() ? null : cut;
	}

	private static EvidenceRecord record(Email email, String excerpt, boolean unread) {
		Map<String, Object> found = new LinkedHashMap<>();
		found.put("sender", email.sender());
		found.put("subject", email.subject());
		found.put("date", (email.receivedAt() != null) ? email.receivedAt().toString() : null);
		found.put("excerpt", excerpt.isEmpty() ? null : excerpt);
		List<String> missing = found.keySet().stream().filter(name -> found.get(name) == null).toList();
		found.keySet().removeAll(missing);
		found.remove("excerpt");
		found.put("unread", unread);
		return EvidenceRecord.of(SourceType.GMAIL, email.messageId(), excerpt, found, missing);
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
