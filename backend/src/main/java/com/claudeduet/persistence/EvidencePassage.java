package com.claudeduet.persistence;

import java.io.Serializable;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Where in an opened email the words are that an answer is based on. The words themselves are not saved. */
@Entity
@Table(name = "evidence_passage")
public class EvidencePassage {

	/** {@code runId} and {@code position} name the {@link Evidence}; {@code start} is counted from 0. */
	@Embeddable
	public record Key(@Column(nullable = false) UUID runId, @Column(nullable = false) int position,
			@Column(nullable = false) int start) implements Serializable {
	}

	@EmbeddedId
	private Key key;

	@Column(nullable = false, updatable = false)
	private int length;

	protected EvidencePassage() {
	}

	public EvidencePassage(UUID runId, int position, int start, int length) {
		this.key = new Key(runId, position, start);
		this.length = length;
	}

	public Key getKey() {
		return key;
	}

	public int getLength() {
		return length;
	}

}
