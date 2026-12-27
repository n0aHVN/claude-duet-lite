package com.claudeduet.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The messages of one chat. Each message is a {@link Run} with its reply. */
@Entity
@Table(name = "conversation")
public class Conversation {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	/** The latest conversation is the one with the newest value. */
	@Column(nullable = false)
	private Instant lastMessageAt = createdAt;

	protected Conversation() {
	}

	public Conversation(UUID userId) {
		this.userId = userId;
	}

	public void messageReceived() {
		this.lastMessageAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getLastMessageAt() {
		return lastMessageAt;
	}

}
