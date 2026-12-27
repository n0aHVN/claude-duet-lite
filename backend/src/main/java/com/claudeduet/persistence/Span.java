package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Audit entry for one step of a run. Never holds credentials, email text or calendar text. */
@Entity
@Table(name = "span")
public class Span {

	public enum Decision {

		ALLOW,
		/** Not run, because the user has to approve it first. */
		ASK, DENY

	}

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, updatable = false)
	private UUID runId;

	@Column(nullable = false, updatable = false)
	private String type;

	@Column(nullable = false, updatable = false)
	private String name;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(updatable = false)
	private Map<String, Object> sanitizedArgs;

	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private Decision decision;

	@Column(nullable = false, updatable = false)
	private String outcome;

	@Column(updatable = false)
	private String errorCode;

	@Column(nullable = false, updatable = false)
	private long durationMs;

	@Column(nullable = false, updatable = false)
	private Instant createdAt = Instant.now();

	protected Span() {
	}

	public Span(UUID runId, String type, String name, Map<String, Object> sanitizedArgs, Decision decision,
			String outcome, String errorCode, long durationMs) {
		this.runId = runId;
		this.type = type;
		this.name = name;
		this.sanitizedArgs = sanitizedArgs;
		this.decision = decision;
		this.outcome = outcome;
		this.errorCode = errorCode;
		this.durationMs = durationMs;
	}

	public UUID getId() {
		return id;
	}

	public UUID getRunId() {
		return runId;
	}

	public String getName() {
		return name;
	}

	public Map<String, Object> getSanitizedArgs() {
		return sanitizedArgs;
	}

	public Decision getDecision() {
		return decision;
	}

	public String getOutcome() {
		return outcome;
	}

	public String getErrorCode() {
		return errorCode;
	}

	public long getDurationMs() {
		return durationMs;
	}

}
