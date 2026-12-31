package com.claudeduet.connectors.gmail;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.persistence.KeptEmail;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.persistence.KeptEmailRepository;
import com.claudeduet.security.TokenCipher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * The emails that the app has read, with preview and text encrypted. It does not know whether an email still exists in
 * Gmail; {@link GmailConnector} asks that before it uses a kept text. See docs/adr/0011-keep-email-text.md
 */
@Component
public class KeptEmails {

	/**
	 * An email in plain text. A missing sender, subject or date is null; {@code text} is null until the email is opened.
	 */
	public record Email(String messageId, String threadId, String sender, String subject, Instant receivedAt,
			String preview, String text, boolean textCut) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Email[]";
		}

	}

	/**
	 * How much an email matters, and why. {@code quoteStart} and {@code quoteLength} say where in the text the reason is;
	 * both are null when the priority is based on no single passage.
	 */
	public record Ranking(Priority priority, String reason, boolean uncertain, boolean suspicious, Integer quoteStart,
			Integer quoteLength) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Ranking[" + priority + "]";
		}

	}

	private final KeptEmailRepository emails;

	private final TokenCipher cipher;

	public KeptEmails(KeptEmailRepository emails, TokenCipher cipher) {
		this.emails = emails;
		this.cipher = cipher;
	}

	/** By Gmail ID, without those that are not kept. A row that cannot be decrypted any more is deleted. */
	public Map<String, Email> find(UUID userId, Collection<String> messageIds) {
		Map<String, Email> found = new HashMap<>();
		if (messageIds.isEmpty()) {
			return found;
		}
		for (KeptEmail row : emails.findByUserIdAndGmailMessageIdIn(userId, messageIds)) {
			try {
				found.put(row.getGmailMessageId(), new Email(row.getGmailMessageId(), row.getGmailThreadId(), row.getSender(),
						row.getSubject(), row.getReceivedAt(), cipher.decrypt(row.getEncryptedPreview()),
						(row.getEncryptedText() != null) ? cipher.decrypt(row.getEncryptedText()) : null, row.isTextCut()));
			}
			catch (RuntimeException ex) {
				// The key was changed or the row was altered, so the email has to be read again
				emails.deleteOne(userId, row.getGmailMessageId());
			}
		}
		return found;
	}

	/** Keeps an email, or adds the text to one that is kept already. One without a date or thread is not kept. */
	public void keep(UUID userId, Email email) {
		byte[] text = (email.text() != null) ? cipher.encrypt(email.text()) : null;
		boolean kept = (text != null) ? emails.setText(userId, email.messageId(), text, email.textCut()) > 0
				: emails.existsByUserIdAndGmailMessageId(userId, email.messageId());
		if (kept || email.receivedAt() == null || email.threadId() == null) {
			return;
		}
		try {
			emails.save(new KeptEmail(userId, email.messageId(), email.threadId(), email.sender(), email.subject(),
					email.receivedAt(), cipher.encrypt(email.preview()), text, email.textCut()));
		}
		catch (DataIntegrityViolationException ex) {
			// Another read of the same email was faster
			if (text != null) {
				emails.setText(userId, email.messageId(), text, email.textCut());
			}
		}
	}

	public void delete(UUID userId, String messageId) {
		emails.deleteOne(userId, messageId);
	}

	/** By Gmail ID, only those that were made with this rubric. */
	public Map<String, Ranking> rankings(UUID userId, Collection<String> messageIds, String rubricVersion) {
		Map<String, Ranking> found = new HashMap<>();
		if (messageIds.isEmpty()) {
			return found;
		}
		for (KeptEmail row : emails.findByUserIdAndGmailMessageIdIn(userId, List.copyOf(messageIds))) {
			if (rubricVersion.equals(row.getRubricVersion())) {
				found.put(row.getGmailMessageId(), ranking(row));
			}
		}
		return found;
	}

	/** By Gmail ID, whatever the rubric was. For an email that was ranked once and is only reported later. */
	public Map<String, Ranking> rankings(UUID userId, Collection<String> messageIds) {
		Map<String, Ranking> found = new HashMap<>();
		if (messageIds.isEmpty()) {
			return found;
		}
		for (KeptEmail row : emails.findByUserIdAndGmailMessageIdIn(userId, List.copyOf(messageIds))) {
			if (row.getPriority() != null) {
				found.put(row.getGmailMessageId(), ranking(row));
			}
		}
		return found;
	}

	private static Ranking ranking(KeptEmail row) {
		return new Ranking(row.getPriority(), row.getPriorityReason(), row.getUncertain(), row.getSuspicious(),
				row.getQuoteStart(), row.getQuoteLength());
	}

	/** Does nothing when the email is not kept any more. */
	public void rank(UUID userId, String messageId, Ranking ranking, String rubricVersion) {
		emails.setRanking(userId, messageId, ranking.priority(), ranking.reason(), ranking.uncertain(),
				ranking.suspicious(), ranking.quoteStart(), ranking.quoteLength(), rubricVersion);
	}

}
