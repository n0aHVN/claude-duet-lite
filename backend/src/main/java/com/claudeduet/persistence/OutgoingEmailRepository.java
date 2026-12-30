package com.claudeduet.persistence;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface OutgoingEmailRepository extends JpaRepository<OutgoingEmail, UUID> {

	/** The content that the user approved. */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE OutgoingEmail e SET e.subject = :subject, e.encryptedText = :text WHERE e.approvalId = :approvalId")
	int setContent(UUID approvalId, String subject, byte[] text);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE OutgoingEmail e SET e.gmailMessageId = :gmailMessageId, e.sentAt = :sentAt
			WHERE e.approvalId = :approvalId""")
	int setSent(UUID approvalId, String gmailMessageId, Instant sentAt);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			DELETE FROM OutgoingEmail e
			WHERE e.approvalId IN (SELECT a.id FROM Approval a WHERE a.userId = :userId)""")
	int deleteAllOf(UUID userId);

}
