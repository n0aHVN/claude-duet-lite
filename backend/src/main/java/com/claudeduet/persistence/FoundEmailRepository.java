package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.claudeduet.persistence.FoundEmail.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Changes are single statements, so that a check that is still running cannot bring back what a disconnect deleted. */
public interface FoundEmailRepository extends JpaRepository<FoundEmail, UUID> {

	/** Saves an email once. The state of the user must still exist, and a disconnect waits for this, so nothing is left after it. */
	@Transactional
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO email_triage (id, user_id, gmail_message_id, received_at, found_at, urgent_only, status)
			SELECT gen_random_uuid(), user_id, :messageId, CAST(:receivedAt AS TIMESTAMPTZ), :foundAt, :urgentOnly, 'NEW'
			FROM email_watch WHERE user_id = :userId FOR KEY SHARE
			ON CONFLICT (user_id, gmail_message_id) DO NOTHING""")
	int add(UUID userId, String messageId, Instant receivedAt, Instant foundAt, boolean urgentOnly);

	/** Oldest first. */
	@Query("""
			SELECT f FROM FoundEmail f WHERE f.userId = :userId AND f.status IN :statuses
			ORDER BY COALESCE(f.receivedAt, f.foundAt), f.gmailMessageId""")
	List<FoundEmail> findOf(UUID userId, Collection<Status> statuses);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE FoundEmail f SET f.urgentOnly = true
			WHERE f.userId = :userId AND f.status <> com.claudeduet.persistence.FoundEmail.Status.DONE""")
	int onlyUrgentFrom(UUID userId);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE FoundEmail f SET f.status = com.claudeduet.persistence.FoundEmail.Status.WAITING
			WHERE f.id IN :ids AND f.status = com.claudeduet.persistence.FoundEmail.Status.NEW""")
	int ranked(Collection<UUID> ids);

	/** One more failed ranking. After {@link FoundEmail#MAX_ATTEMPTS} the email is not ranked any more. */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE FoundEmail f SET f.attempts = f.attempts + 1,
			f.status = CASE WHEN f.attempts + 1 >= 3 THEN com.claudeduet.persistence.FoundEmail.Status.FAILED
			ELSE com.claudeduet.persistence.FoundEmail.Status.NEW END
			WHERE f.id IN :ids AND f.status IN (com.claudeduet.persistence.FoundEmail.Status.NEW,
			com.claudeduet.persistence.FoundEmail.Status.WAITING)""")
	int notRanked(Collection<UUID> ids);

	/**
	 * {@code runId} is the message that reports them, or null.
	 * @return how many were still open
	 */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE FoundEmail f SET f.status = com.claudeduet.persistence.FoundEmail.Status.DONE, f.doneAt = :now,
			f.reportedRunId = :runId
			WHERE f.id IN :ids AND f.status <> com.claudeduet.persistence.FoundEmail.Status.DONE""")
	int done(Collection<UUID> ids, UUID runId, Instant now);

	@Transactional
	@Modifying
	@Query("DELETE FROM FoundEmail f WHERE f.userId = :userId AND f.doneAt < :limit")
	int deleteDoneBefore(UUID userId, Instant limit);

	@Transactional
	@Modifying
	@Query("DELETE FROM FoundEmail f WHERE f.userId = :userId")
	int deleteAllOf(UUID userId);

}
