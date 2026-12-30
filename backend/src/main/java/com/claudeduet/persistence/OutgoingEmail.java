package com.claudeduet.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The email on a card. Its text is encrypted before it gets here. */
@Entity
@Table(name = "outgoing_email")
public class OutgoingEmail {

	@Id
	private UUID approvalId;

	/** The answered email. Null for a new email, like the thread. */
	@Column(updatable = false)
	private String replyToMessageId;

	@Column(updatable = false)
	private String threadId;

	/** The address only. */
	@Column(nullable = false, updatable = false)
	private String recipient;

	/** Null when the email has none, and for a new email. */
	@Column(updatable = false)
	private String recipientName;

	@Column(nullable = false)
	private String subject;

	@Column(nullable = false)
	private byte[] encryptedText;

	/** Null until Gmail confirmed it, like the time. */
	private String gmailMessageId;

	private Instant sentAt;

	protected OutgoingEmail() {
	}

	public OutgoingEmail(UUID approvalId, String replyToMessageId, String threadId, String recipient,
			String recipientName, String subject, byte[] encryptedText) {
		this.approvalId = approvalId;
		this.replyToMessageId = replyToMessageId;
		this.threadId = threadId;
		this.recipient = recipient;
		this.recipientName = recipientName;
		this.subject = subject;
		this.encryptedText = encryptedText;
	}

	public UUID getApprovalId() {
		return approvalId;
	}

	public String getReplyToMessageId() {
		return replyToMessageId;
	}

	public String getThreadId() {
		return threadId;
	}

	public String getRecipient() {
		return recipient;
	}

	public String getRecipientName() {
		return recipientName;
	}

	public String getSubject() {
		return subject;
	}

	public byte[] getEncryptedText() {
		return encryptedText;
	}

	public String getGmailMessageId() {
		return gmailMessageId;
	}

	public Instant getSentAt() {
		return sentAt;
	}

}
