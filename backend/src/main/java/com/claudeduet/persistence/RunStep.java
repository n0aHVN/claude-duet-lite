package com.claudeduet.persistence;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One finished step of a run that has not ended, or something that a run changed. A read never holds its content. */
@Entity
@Table(name = "run_step")
public class RunStep {

	public enum Kind {

		MODEL, READ, CHANGE

	}

	/** Only a change is saved before it is done. */
	public enum Status {

		STARTED, DONE

	}

	@Embeddable
	public record Key(@Column(nullable = false) UUID runId, @Column(nullable = false) String stepKey)
			implements Serializable {
	}

	@EmbeddedId
	private Key key;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Kind kind;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Status status;

	private String promptHash;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> result;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	protected RunStep() {
	}

	private RunStep(UUID runId, String stepKey, Kind kind, Status status, String promptHash, Map<String, Object> result) {
		this.key = new Key(runId, stepKey);
		this.kind = kind;
		this.status = status;
		this.promptHash = promptHash;
		this.result = result;
	}

	public static RunStep model(UUID runId, String stepKey, String promptHash, Map<String, Object> answer) {
		return new RunStep(runId, stepKey, Kind.MODEL, Status.DONE, promptHash, answer);
	}

	public static RunStep read(UUID runId, String stepKey, Map<String, Object> found) {
		return new RunStep(runId, stepKey, Kind.READ, Status.DONE, null, found);
	}

	/** {@code made} is null while the change is only started. */
	public static RunStep change(UUID runId, String stepKey, Map<String, Object> made) {
		return new RunStep(runId, stepKey, Kind.CHANGE, (made == null) ? Status.STARTED : Status.DONE, null, made);
	}

	public Key getKey() {
		return key;
	}

	public Kind getKind() {
		return kind;
	}

	public Status getStatus() {
		return status;
	}

	public String getPromptHash() {
		return promptHash;
	}

	public Map<String, Object> getResult() {
		return result;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
