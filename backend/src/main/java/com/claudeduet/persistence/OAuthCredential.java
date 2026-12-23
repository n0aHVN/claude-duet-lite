package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The Google connection. The database allows one row in total, through its {@code singleton} column,
 * which is always true and therefore not mapped here.
 */
@Entity
@Table(name = "oauth_credential")
public class OAuthCredential {

	public enum Status {

		ACTIVE, REAUTH_REQUIRED

	}

	@Id
	private UUID userId;

	@Column(nullable = false)
	private byte[] encryptedRefreshToken;

	/** Space-separated, as Google returns them. */
	@Column(nullable = false)
	private String grantedScopes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Status status;

	@Column(nullable = false, updatable = false)
	private Instant connectedAt = Instant.now();

	@Column(nullable = false)
	private Instant updatedAt;

	protected OAuthCredential() {
	}

	public OAuthCredential(UUID userId, byte[] encryptedRefreshToken, Set<String> grantedScopes) {
		this.userId = userId;
		renew(encryptedRefreshToken, grantedScopes);
	}

	/** Records a new sign-in by the same account. */
	public final void renew(byte[] encryptedRefreshToken, Set<String> grantedScopes) {
		this.encryptedRefreshToken = encryptedRefreshToken;
		this.grantedScopes = String.join(" ", new TreeSet<>(grantedScopes));
		this.status = Status.ACTIVE;
		this.updatedAt = Instant.now();
	}

	public void requireReauth() {
		this.status = Status.REAUTH_REQUIRED;
		this.updatedAt = Instant.now();
	}

	public UUID getUserId() {
		return userId;
	}

	public byte[] getEncryptedRefreshToken() {
		return encryptedRefreshToken;
	}

	public Set<String> getGrantedScopes() {
		return Set.of(grantedScopes.split(" "));
	}

	public Status getStatus() {
		return status;
	}

	public Instant getConnectedAt() {
		return connectedAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
