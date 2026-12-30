package com.claudeduet.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import com.claudeduet.persistence.CalendarChange.Reason;
import com.claudeduet.persistence.CalendarChange.State;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface CalendarChangeRepository extends JpaRepository<CalendarChange, CalendarChange.Key> {

	List<CalendarChange> findByKeyApprovalIdOrderByKeyPosition(UUID approvalId);

	/** Events of these emails that the user did not want: on a denied card, or without a tick on an approved one. */
	@Query("""
			SELECT c FROM CalendarChange c WHERE c.sourceMessageId IN :messageIds AND c.key.approvalId IN (
			SELECT a.id FROM Approval a WHERE a.userId = :userId
			AND (a.state = com.claudeduet.persistence.Approval.State.DENIED OR c.ticked = FALSE))""")
	List<CalendarChange> findUnwanted(UUID userId, Collection<String> messageIds);

	/**
	 * What the user approved, or left out.
	 * @return 0 when Google was disconnected meanwhile
	 */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE CalendarChange c SET c.encryptedValues = :values, c.fingerprint = :fingerprint, c.ticked = :ticked
			WHERE c.key = :key AND c.state = com.claudeduet.persistence.CalendarChange.State.PROPOSED""")
	int setApproved(CalendarChange.Key key, byte[] values, String fingerprint, boolean ticked);

	/** @return 0 when it is no longer in the state {@code from}, or gone */
	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE CalendarChange c SET c.state = :to, c.reason = :reason WHERE c.key = :key AND c.state = :from")
	int change(CalendarChange.Key key, State from, State to, Reason reason);

	@Transactional
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			DELETE FROM CalendarChange c
			WHERE c.key.approvalId IN (SELECT a.id FROM Approval a WHERE a.userId = :userId)""")
	int deleteAllOf(UUID userId);

}
