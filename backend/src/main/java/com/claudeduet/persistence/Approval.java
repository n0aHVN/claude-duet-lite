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
 * An action that waits for the decision of the user, and what became of it. A row changes only through
 * {@link ApprovalRepository}, because two presses can meet the same card at once.
 */
@Entity
@Table(name = "approval")
public class Approval {

	public enum Action {

		SEND_REPLY, SEND_NEW_EMAIL, CHANGE_CALENDAR

	}

	/** Only the first two can change. */
	public enum State {

		WAITING, SENDING, SENT, FAILED, UNKNOWN, DENIED, EXPIRED, REPLACED, CANCELLED

	}

	@Id
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID runId;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private Action action;

	/** Of the exact content. Another one is saved when the user edited the content and approved it. */
	@Column(nullable = false)
	private String fingerprint;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private State state;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	@Column(nullable = false, updatable = false)
	private Instant expiresAt;

	/** Null while the card waits. */
	private Instant decidedAt;

	/** The card stands below a daily brief. Only for events. */
	@Column(nullable = false, updatable = false)
	private boolean fromBrief;

	/** This brief could not read a source, so its run stays PARTIAL whatever the user decides. */
	@Column(nullable = false, updatable = false)
	private boolean sourceMissing;

	/** The card that this one took the place of after a correction in the chat, otherwise null. */
	@Column(updatable = false)
	private UUID replacesId;

	protected Approval() {
	}

	public Approval(UUID runId, UUID userId, Action action, String fingerprint, Instant createdAt, Instant expiresAt) {
		this.id = UUID.randomUUID();
		this.runId = runId;
		this.userId = userId;
		this.action = action;
		this.fingerprint = fingerprint;
		this.state = State.WAITING;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	/** For events that a daily brief found. */
	public Approval ofBrief(boolean sourceMissing) {
		this.fromBrief = true;
		this.sourceMissing = sourceMissing;
		return this;
	}

	/** For a card with corrected events. */
	public Approval replacing(UUID older) {
		this.replacesId = older;
		return this;
	}

	public UUID getId() {
		return id;
	}

	public UUID getRunId() {
		return runId;
	}

	public UUID getUserId() {
		return userId;
	}

	public Action getAction() {
		return action;
	}

	public String getFingerprint() {
		return fingerprint;
	}

	public State getState() {
		return state;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getDecidedAt() {
		return decidedAt;
	}

	public boolean isFromBrief() {
		return fromBrief;
	}

	public boolean isSourceMissing() {
		return sourceMissing;
	}

	public UUID getReplacesId() {
		return replacesId;
	}

}
