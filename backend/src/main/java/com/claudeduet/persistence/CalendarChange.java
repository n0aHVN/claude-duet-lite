package com.claudeduet.persistence;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** One line of a card: a new event, or a new time for an existing one. Its values are encrypted before they get here. It changes only through its repository. */
@Entity
@Table(name = "calendar_change")
public class CalendarChange {

	/** An event that was not ticked stays {@code PROPOSED}. {@code STARTED} is saved before the request goes out. */
	public enum State {

		PROPOSED, STARTED, DONE, NOT_DONE, UNKNOWN

	}

	public enum Kind {

		CREATE, MOVE

	}

	/** Why an event was certainly not created or moved. {@code EVENT_CHANGED} is only for a move. */
	public enum Reason {

		ALREADY_THERE, REFUSED, NO_PERMISSION, CALENDAR_UNREADABLE, TOO_LATE, EVENT_CHANGED

	}

	/** {@code position} starts at 1, in the order of the start. */
	@Embeddable
	public record Key(@Column(nullable = false) UUID approvalId, @Column(nullable = false) int position)
			implements Serializable {
	}

	@EmbeddedId
	private Key key;

	/** Gmail ID of the email that announces the event. Null when the user described it in the chat. */
	@Column(updatable = false)
	private String sourceMessageId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private Kind kind;

	/** What Google calls the event that is moved, and its state on the card. Both are null for a new event. */
	@Column(updatable = false)
	private String eventId;

	@Column(updatable = false)
	private String eventVersion;

	@Column(nullable = false)
	private byte[] encryptedValues;

	/** Of the exact values. Another one is saved when the user edited them and approved them. */
	@Column(nullable = false)
	private String fingerprint;

	@Column(nullable = false)
	private boolean ticked;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private State state;

	/** Only for {@code NOT_DONE}. */
	@Enumerated(EnumType.STRING)
	private Reason reason;

	protected CalendarChange() {
	}

	/** {@code eventId} and {@code eventVersion} are both null for a new event. */
	public CalendarChange(UUID approvalId, int position, String sourceMessageId, String eventId, String eventVersion,
			byte[] encryptedValues, String fingerprint) {
		this.key = new Key(approvalId, position);
		this.sourceMessageId = sourceMessageId;
		this.kind = (eventId != null) ? Kind.MOVE : Kind.CREATE;
		this.eventId = eventId;
		this.eventVersion = eventVersion;
		this.encryptedValues = encryptedValues;
		this.fingerprint = fingerprint;
		this.ticked = true;
		this.state = State.PROPOSED;
	}

	public Key getKey() {
		return key;
	}

	public String getSourceMessageId() {
		return sourceMessageId;
	}

	public Kind getKind() {
		return kind;
	}

	public String getEventId() {
		return eventId;
	}

	public String getEventVersion() {
		return eventVersion;
	}

	public byte[] getEncryptedValues() {
		return encryptedValues;
	}

	public String getFingerprint() {
		return fingerprint;
	}

	public boolean isTicked() {
		return ticked;
	}

	public State getState() {
		return state;
	}

	public Reason getReason() {
		return reason;
	}

}
