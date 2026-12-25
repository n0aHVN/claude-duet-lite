package com.claudeduet.persistence;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Which pattern one run got, and why. */
@Entity
@Table(name = "route_decision")
public class RouteDecision {

	@Id
	private UUID runId;

	/** Null when the model gave no valid description. */
	@Enumerated(EnumType.STRING)
	@Column(updatable = false)
	private RoutePattern recommendedPattern;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, updatable = false)
	private RoutePattern selectedPattern;

	/** Set only for {@link RoutePattern#WORKFLOW}. */
	@Column(updatable = false)
	private String workflow;

	/** Null when the model gave no valid description. */
	@Column(updatable = false)
	private Double confidence;

	/** Written by code, never by the model. */
	@Column(nullable = false, updatable = false)
	private String reason;

	protected RouteDecision() {
	}

	public RouteDecision(UUID runId, RoutePattern recommendedPattern, RoutePattern selectedPattern, String workflow,
			Double confidence, String reason) {
		this.runId = runId;
		this.recommendedPattern = recommendedPattern;
		this.selectedPattern = selectedPattern;
		this.workflow = workflow;
		this.confidence = confidence;
		this.reason = reason;
	}

	public UUID getRunId() {
		return runId;
	}

	public RoutePattern getRecommendedPattern() {
		return recommendedPattern;
	}

	public RoutePattern getSelectedPattern() {
		return selectedPattern;
	}

	public String getWorkflow() {
		return workflow;
	}

	public Double getConfidence() {
		return confidence;
	}

	public String getReason() {
		return reason;
	}

}
