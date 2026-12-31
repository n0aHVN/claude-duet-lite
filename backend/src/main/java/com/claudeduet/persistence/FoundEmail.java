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
 * An email that the email watch found, and what became of it. It has no sender, subject or text: these are in
 * {@link KeptEmail}. Changed only through {@link FoundEmailRepository}.
 */
@Entity
@Table(name = "email_triage")
public class FoundEmail {

	public enum Status {

		/** Has no priority yet. */
		NEW,
		/** Has a priority and waits for a message. */
		WAITING,
		/** Could not be ranked. */
		FAILED,
		/** Reported, or there is nothing to report. */
		DONE

	}

	/** So often the watch tries to rank an email. */
	public static final int MAX_ATTEMPTS = 3;

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false, updatable = false)
	private String gmailMessageId;

	@Column(updatable = false)
	private Instant receivedAt;

	@Column(nullable = false, updatable = false)
	private Instant foundAt;

	@Column(nullable = false)
	private boolean urgentOnly;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Status status;

	@Column(nullable = false)
	private int attempts;

	private UUID reportedRunId;

	private Instant doneAt;

	protected FoundEmail() {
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

	/** Null when Gmail gave no date. */
	public Instant getReceivedAt() {
		return receivedAt;
	}

	public Instant getFoundAt() {
		return foundAt;
	}

	/** Whether it is reported only when it is urgent, because a catch-up met it. */
	public boolean isUrgentOnly() {
		return urgentOnly;
	}

	public Status getStatus() {
		return status;
	}

	/** Failed rankings. */
	public int getAttempts() {
		return attempts;
	}

	/** The message that reported it, or null. */
	public UUID getReportedRunId() {
		return reportedRunId;
	}

	public Instant getDoneAt() {
		return doneAt;
	}

}
