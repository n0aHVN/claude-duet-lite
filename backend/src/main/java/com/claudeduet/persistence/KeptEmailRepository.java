package com.claudeduet.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.claudeduet.persistence.KeptEmail.Priority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

/** Every method names the user, because a Gmail ID alone does not say whose email it is. */
public interface KeptEmailRepository extends JpaRepository<KeptEmail, UUID> {

	List<KeptEmail> findByUserIdAndGmailMessageIdIn(UUID userId, Collection<String> gmailMessageIds);

	boolean existsByUserIdAndGmailMessageId(UUID userId, String gmailMessageId);

	/** @return 0 when the email is not kept */
	@Transactional
	@Modifying
	@Query("""
			UPDATE KeptEmail e SET e.encryptedText = :text, e.textCut = :cut
			WHERE e.userId = :userId AND e.gmailMessageId = :messageId""")
	int setText(UUID userId, String messageId, byte[] text, boolean cut);

	/** @return 0 when the email is not kept */
	@Transactional
	@Modifying
	@Query("""
			UPDATE KeptEmail e SET e.priority = :priority, e.priorityReason = :reason, e.uncertain = :uncertain,
			e.suspicious = :suspicious, e.quoteStart = :quoteStart, e.quoteLength = :quoteLength,
			e.rubricVersion = :rubricVersion
			WHERE e.userId = :userId AND e.gmailMessageId = :messageId""")
	int setRanking(UUID userId, String messageId, Priority priority, String reason, boolean uncertain,
			boolean suspicious, Integer quoteStart, Integer quoteLength, String rubricVersion);

	@Transactional
	@Modifying
	@Query("DELETE FROM KeptEmail e WHERE e.userId = :userId AND e.gmailMessageId = :messageId")
	int deleteOne(UUID userId, String messageId);

	@Transactional
	@Modifying
	@Query("DELETE FROM KeptEmail e WHERE e.userId = :userId")
	int deleteAllOf(UUID userId);

}
