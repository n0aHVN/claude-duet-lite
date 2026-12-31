package com.claudeduet.persistence;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface RunRepository extends JpaRepository<Run, UUID> {

	/** The newest messages of the user in a conversation that got a reply, newest first. App messages are left out. */
	List<Run> findTop50ByConversationIdAndRequestIsNotNullAndStatusIsNotNullOrderByStartedAtDesc(UUID conversationId);

	/** The same, also those without a reply. */
	List<Run> findTop50ByConversationIdAndRequestIsNotNullOrderByStartedAtDesc(UUID conversationId);

	/** Everything that the page shows, newest first: messages of the user and of the app. */
	List<Run> findTop100ByConversationIdOrderByStartedAtDesc(UUID conversationId);

	/** App messages that no page has shown yet, oldest first. */
	List<Run> findTop50ByUserIdAndScheduleKeyIsNotNullAndConversationIdIsNotNullAndReadAtIsNullOrderByStartedAt(UUID userId);

	/** @return 0 when the user has no such app message */
	@Modifying
	@Transactional
	@Query("""
			UPDATE Run r SET r.readAt = COALESCE(r.readAt, :now)
			WHERE r.id = :id AND r.userId = :userId AND r.scheduleKey IS NOT NULL AND r.conversationId IS NOT NULL""")
	int markRead(UUID id, UUID userId, Instant now);

	Optional<Run> findByIdAndUserId(UUID id, UUID userId);

	/** What the user typed last. */
	Optional<Run> findFirstByUserIdAndRequestIsNotNullOrderByStartedAtDesc(UUID userId);

	boolean existsByUserIdAndScheduleKey(UUID userId, String scheduleKey);

	/** Holds the run until the transaction ends. Empty when it has ended. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT r FROM Run r WHERE r.id = :id AND r.status IS NULL")
	Optional<Run> lockOpen(UUID id);

	/** Ends every open run of the email watch. */
	@Modifying
	@Transactional
	@Query("""
			UPDATE Run r SET r.status = com.claudeduet.persistence.Run.Status.FAILED, r.stopReason = :stopReason,
			r.finishedAt = :now WHERE r.userId = :userId AND r.status IS NULL AND r.scheduleKey IS NOT NULL""")
	void endOpenWatchOf(UUID userId, String stopReason, Instant now);

	/** Open runs whose last sign of life is older than {@code limit}. */
	@Query("""
			SELECT r FROM Run r WHERE r.status IS NULL AND r.startedAt < :limit
			AND NOT EXISTS (SELECT s FROM RunStep s WHERE s.key.runId = r.id AND s.createdAt >= :limit)""")
	List<Run> findOpenSince(Instant limit);

	@Query("SELECT r.id FROM Run r WHERE r.status IS NULL")
	List<UUID> findOpenIds();

	/** Ends every open run of the user. A run that is being handled right now still writes its own end. */
	@Modifying
	@Transactional
	@Query("""
			UPDATE Run r SET r.status = com.claudeduet.persistence.Run.Status.FAILED, r.stopReason = :stopReason,
			r.reply = :reply, r.finishedAt = :now WHERE r.userId = :userId AND r.status IS NULL""")
	void endOpenOf(UUID userId, String stopReason, String reply, Instant now);

	/**
	 * Adds one model call to the totals. Tokens are null before the first call. The cost becomes and stays null
	 * when a call has none, because null plus a number is null. One statement, so parallel calls cannot get lost.
	 */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query(nativeQuery = true, value = """
			UPDATE run
			SET cost = CASE WHEN tokens IS NULL THEN 0 ELSE cost END + CAST(:cost AS NUMERIC),
			    tokens = COALESCE(tokens, 0) + :tokens
			WHERE id = :runId""")
	int addModelCall(UUID runId, int tokens, BigDecimal cost);

}
