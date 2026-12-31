package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Changes are single statements, so that a check that is still running cannot bring back what a disconnect deleted. */
public interface EmailWatchStateRepository extends JpaRepository<EmailWatchState, UUID> {

	/** Nothing happens when there is a state already. */
	@Transactional
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO email_watch (user_id, started_at, checked_until) VALUES (:userId, :now, :now)
			ON CONFLICT (user_id) DO NOTHING""")
	int start(UUID userId, Instant now);

	/** Holds the row until the transaction ends. Empty after a disconnect. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT w FROM EmailWatchState w WHERE w.userId = :userId")
	Optional<EmailWatchState> lock(UUID userId);

	/** Never goes back. */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailWatchState w SET w.checkedUntil = :until WHERE w.userId = :userId AND w.checkedUntil < :until")
	int setCheckedUntil(UUID userId, Instant until);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailWatchState w SET w.lastErrorCode = :code WHERE w.userId = :userId")
	int setLastErrorCode(UUID userId, String code);

	/** Only when the user was told about one of these failures. */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE EmailWatchState w SET w.lastErrorCode = NULL WHERE w.userId = :userId AND w.lastErrorCode IN :codes")
	int clearErrorCode(UUID userId, Collection<String> codes);

	@Transactional
	@Modifying
	@Query("DELETE FROM EmailWatchState w WHERE w.userId = :userId")
	int deleteAllOf(UUID userId);

}
