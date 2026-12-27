package com.claudeduet.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An email that the app has read. Preview and text are encrypted before they get here. A row changes only through
 * {@link KeptEmailRepository}, because several reads can meet the same email at once.
 */
@Entity
@Table(name = "email")
public class KeptEmail {

	public enum Priority {

		HIGH, NORMAL, LOW

	}

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false, updatable = false)
	private String gmailMessageId;

	@Column(nullable = false, updatable = false)
	private String gmailThreadId;

	@Column(updatable = false)
	private String sender;

	@Column(updatable = false)
	private String subject;

	@Column(nullable = false, updatable = false)
	private Instant receivedAt;

	@Column(nullable = false)
	private byte[] encryptedPreview;

	/** Null until the email is opened. */
	private byte[] encryptedText;

	/** Whether the email is longer than the kept text. */
	@Column(nullable = false)
	private boolean textCut;

	/** Null until the email is ranked, like the other values of the ranking. */
	@Enumerated(EnumType.STRING)
	private Priority priority;

	private String priorityReason;

	private Boolean uncertain;

	private Boolean suspicious;

	private Integer quoteStart;

	private Integer quoteLength;

	/** The rubric that led to this priority. With another one the email is ranked again. */
	private String rubricVersion;

	@Column(nullable = false, updatable = false)
	private Instant firstReadAt;

	/** Always null until CDL-54 deletes emails by age. */
	private Instant expiresAt;

	protected KeptEmail() {
	}

	public KeptEmail(UUID userId, String gmailMessageId, String gmailThreadId, String sender, String subject,
			Instant receivedAt, byte[] encryptedPreview, byte[] encryptedText, boolean textCut) {
		this.id = UUID.randomUUID();
		this.userId = userId;
		this.gmailMessageId = gmailMessageId;
		this.gmailThreadId = gmailThreadId;
		this.sender = sender;
		this.subject = subject;
		this.receivedAt = receivedAt;
		this.encryptedPreview = encryptedPreview;
		this.encryptedText = encryptedText;
		this.textCut = textCut;
		this.firstReadAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public String getGmailMessageId() {
		return gmailMessageId;
	}

	public String getGmailThreadId() {
		return gmailThreadId;
	}

	public String getSender() {
		return sender;
	}

	public String getSubject() {
		return subject;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}

	public byte[] getEncryptedPreview() {
		return encryptedPreview;
	}

	public byte[] getEncryptedText() {
		return encryptedText;
	}

	public boolean isTextCut() {
		return textCut;
	}

	public Priority getPriority() {
		return priority;
	}

	public String getPriorityReason() {
		return priorityReason;
	}

	public Boolean getUncertain() {
		return uncertain;
	}

	public Boolean getSuspicious() {
		return suspicious;
	}

	public Integer getQuoteStart() {
		return quoteStart;
	}

	public Integer getQuoteLength() {
		return quoteLength;
	}

	public String getRubricVersion() {
		return rubricVersion;
	}

	public Instant getFirstReadAt() {
		return firstReadAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

}
