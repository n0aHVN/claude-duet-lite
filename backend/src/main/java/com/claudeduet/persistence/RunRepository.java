package com.claudeduet.persistence;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RunRepository extends JpaRepository<Run, UUID> {

	/** The newest messages of a conversation that got a reply, newest first. */
	List<Run> findTop50ByConversationIdAndStatusIsNotNullOrderByStartedAtDesc(UUID conversationId);

	/** The newest messages of a conversation, also those without a reply, newest first. */
	List<Run> findTop50ByConversationIdOrderByStartedAtDesc(UUID conversationId);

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
