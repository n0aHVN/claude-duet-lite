package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.persistence.Approval.State;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Each change names the state that it expects, so of two changes at the same time only one happens. */
public interface ApprovalRepository extends JpaRepository<Approval, UUID> {

	Optional<Approval> findByIdAndUserId(UUID id, UUID userId);

	List<Approval> findByRunIdIn(Collection<UUID> runIds);

	/** Those of a conversation that can still change. */
	@Query("""
			SELECT a FROM Approval a WHERE a.state IN (com.claudeduet.persistence.Approval.State.WAITING,
			com.claudeduet.persistence.Approval.State.SENDING)
			AND a.runId IN (SELECT r.id FROM Run r WHERE r.conversationId = :conversationId)""")
	List<Approval> findOpenOf(UUID conversationId);

	List<Approval> findByUserIdAndState(UUID userId, State state);

	/**
	 * The user approved the content with this fingerprint.
	 * @return 0 when it was decided before or its time is over
	 */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Approval a SET a.state = com.claudeduet.persistence.Approval.State.SENDING,
			a.fingerprint = :fingerprint, a.decidedAt = :now
			WHERE a.id = :id AND a.state = com.claudeduet.persistence.Approval.State.WAITING AND a.expiresAt > :now""")
	int approve(UUID id, String fingerprint, Instant now);

	/** @return 0 when it is no longer in the state {@code from} */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE Approval a SET a.state = :to, a.decidedAt = COALESCE(a.decidedAt, :now)
			WHERE a.id = :id AND a.state = :from""")
	int change(UUID id, State from, State to, Instant now);

}
