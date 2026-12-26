package com.claudeduet.persistence;

import java.io.Serializable;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

import com.claudeduet.connectors.SourceType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/**
 * An email or event that a reply names, with the details that a later question can be about. It has no place for the text
 * of an email or the description of an event. A detail that the source does not have is null.
 */
@Entity
@Table(name = "evidence")
public class Evidence {

	/** {@code position} starts at 1, in the order in which the reply names its sources. */
	@Embeddable
	public record Key(@Column(nullable = false) UUID runId, @Column(nullable = false) int position)
			implements Serializable {
	}

	@EmbeddedId
	private Key key;

	@Column(nullable = false, updatable = false)
	private String sourceId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private SourceType sourceType;

	@Column(nullable = false, updatable = false)
	private String providerId;

	/** When Google was read. A reply that reuses the item keeps the old time. */
	@Column(nullable = false, updatable = false)
	private Instant retrievedAt;

	@Column(updatable = false)
	private String sender;

	@Column(updatable = false)
	private String subject;

	@Column(updatable = false)
	private Instant sentAt;

	@Column(updatable = false)
	private String title;

	/** An event of whole days starts at 00:00 UTC of its first day, because it has no time zone. */
	@Column(updatable = false)
	private Instant startsAt;

	/** The end is not part of the event, as at Google: whole days end at 00:00 UTC of the day after the last one. */
	@Column(updatable = false)
	private Instant endsAt;

	@Column(updatable = false)
	private Boolean allDay;

	protected Evidence() {
	}

	private Evidence(UUID runId, int position, SourceType sourceType, String providerId, Instant retrievedAt) {
		this.key = new Key(runId, position);
		this.sourceId = sourceType.name().toLowerCase(Locale.ROOT) + ":" + providerId;
		this.sourceType = sourceType;
		this.providerId = providerId;
		this.retrievedAt = retrievedAt;
	}

	public static Evidence email(UUID runId, int position, String providerId, Instant retrievedAt, String sender,
			String subject, Instant sentAt) {
		Evidence email = new Evidence(runId, position, SourceType.GMAIL, providerId, retrievedAt);
		email.sender = sender;
		email.subject = subject;
		email.sentAt = sentAt;
		return email;
	}

	public static Evidence event(UUID runId, int position, String providerId, Instant retrievedAt, String title,
			Instant startsAt, Instant endsAt, Boolean allDay) {
		Evidence event = new Evidence(runId, position, SourceType.CALENDAR, providerId, retrievedAt);
		event.title = title;
		event.startsAt = startsAt;
		event.endsAt = endsAt;
		event.allDay = allDay;
		return event;
	}

	public Key getKey() {
		return key;
	}

	public String getSourceId() {
		return sourceId;
	}

	public SourceType getSourceType() {
		return sourceType;
	}

	public String getProviderId() {
		return providerId;
	}

	public Instant getRetrievedAt() {
		return retrievedAt;
	}

	public String getSender() {
		return sender;
	}

	public String getSubject() {
		return subject;
	}

	public Instant getSentAt() {
		return sentAt;
	}

	public String getTitle() {
		return title;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public Instant getEndsAt() {
		return endsAt;
	}

	public Boolean getAllDay() {
		return allDay;
	}

}
