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

	/** The end of a run that was interrupted and can no longer be continued. */
	public static final String INTERRUPTED = "INTERRUPTED";

	public static final String INTERRUPTED_REPLY = "This was interrupted and can no longer be continued. Please ask again.";

	/** Null for runs from before conversations were saved. */
	@Column(updatable = false)
	private UUID conversationId;

	/** The message before this one that got a reply. Set by code, null for the first one. */
	@Column(updatable = false)
	private UUID previousRunId;

	/** Text for the user; null until the run ends. */
	private String reply;

	/** Only {@link RunRepository#addModelCall} writes the totals, so saving a run cannot overwrite them. */
	@Column(insertable = false, updatable = false)
	private Integer tokens;

	/** Null when a model call did not report its cost. */
	@Column(precision = 12, scale = 6, insertable = false, updatable = false)
	private BigDecimal cost;

	@Column(nullable = false, updatable = false)
	private Instant startedAt = Instant.now();

	private Instant finishedAt;

	protected Run() {
	}

	public Run(UUID userId, String request) {
		this(userId, request, null, null);
	}

	public Run(UUID userId, String request, UUID conversationId, UUID previousRunId) {
		this.userId = userId;
		this.request = request;
		this.conversationId = conversationId;
		this.previousRunId = previousRunId;
	}

	public void end(Status status, String stopReason, String reply) {
		if (this.status != null) {
			throw new IllegalStateException("The run has already ended");
		}
		this.status = status;
		this.stopReason = stopReason;
		this.reply = reply;
		this.finishedAt = Instant.now();
	}

	/** The result of an action that waited for the user. */
	public void decided(Status status, String stopReason, String reply) {
		if (this.status != Status.WAITING_APPROVAL) {
			throw new IllegalStateException("The run does not wait for the user");
		}
		this.status = status;
		this.stopReason = stopReason;
		this.reply = reply;
	}

	/** The same for a reply that stays, such as a brief: {@code line} says below it what became of the action. */
	public void decidedBelow(Status status, String stopReason, String line) {
		decided(status, stopReason, reply + "\n\n" + line);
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

	public String getStopReason() {
		return stopReason;
	}

	public UUID getConversationId() {
		return conversationId;
	}

	public UUID getPreviousRunId() {
		return previousRunId;
	}

	public String getReply() {
		return reply;
	}

	public Integer getTokens() {
		return tokens;
	}

	public BigDecimal getCost() {
		return cost;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getFinishedAt() {
		return finishedAt;
	}

}
