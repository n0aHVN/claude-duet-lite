package com.claudeduet.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** How far the email watch of one user has looked. Changed only through {@link EmailWatchStateRepository}. */
@Entity
@Table(name = "email_watch")
public class EmailWatchState {

	@Id
	private UUID userId;

	@Column(nullable = false, updatable = false)
	private Instant startedAt;

	@Column(nullable = false)
	private Instant checkedUntil;

	private String lastErrorCode;

	protected EmailWatchState() {
	}

	public UUID getUserId() {
		return userId;
	}

	/** The very first check. No older email counts. */
	public Instant getStartedAt() {
		return startedAt;
	}

	/** Every email up to here has been looked at. */
	public Instant getCheckedUntil() {
		return checkedUntil;
	}

	/** The failure that the user was told about last. Null when everything works. */
	public String getLastErrorCode() {
		return lastErrorCode;
	}

}
