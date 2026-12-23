package com.claudeduet.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One request handled by the assistant. */
@Entity
@Table(name = "run")
public class Run {

	/** Terminal states; a run that is still working has none. */
	public enum Status {

		COMPLETED, PARTIAL, WAITING_APPROVAL, FAILED, LIMIT_REACHED

	}

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID userId;

	@Column(nullable = false, updatable = false)
	private String request;

	@Enumerated(EnumType.STRING)
	private Status status;

	private String stopReason;

	private String promptVersion;

	private String modelId;

	private Integer tokens;

	@Column(precision = 12, scale = 6)
	private BigDecimal cost;

	@Column(nullable = false, updatable = false)
	private Instant startedAt = Instant.now();

	private Instant finishedAt;

	protected Run() {
	}

	public Run(UUID userId, String request) {
		this.userId = userId;
		this.request = request;
	}

	public UUID getId() {
		return id;
	}

	public UUID getUserId() {
		return userId;
	}

	public String getRequest() {
		return request;
	}

	public Status getStatus() {
		return status;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

}
