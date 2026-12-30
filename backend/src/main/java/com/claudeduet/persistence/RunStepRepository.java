package com.claudeduet.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface RunStepRepository extends JpaRepository<RunStep, RunStep.Key> {

	List<RunStep> findByKeyRunId(UUID runId);

	Optional<RunStep> findFirstByKeyRunIdOrderByCreatedAtDesc(UUID runId);

	@Query("SELECT max(s.createdAt) FROM RunStep s WHERE s.key.runId = :runId")
	Optional<Instant> lastOf(UUID runId);

	@Modifying
	@Transactional
	@Query("DELETE FROM RunStep s WHERE s.key.runId = :runId AND s.key.stepKey IN :stepKeys")
	void deleteSteps(UUID runId, Collection<String> stepKeys);

	/**
	 * Saves the key of a change before it is made.
	 * @return 0 when it is there already, so the change may not be made again
	 */
	@Modifying
	@Transactional
	@Query(nativeQuery = true, value = """
			INSERT INTO run_step (run_id, step_key, kind, status, created_at)
			VALUES (:runId, :stepKey, 'CHANGE', 'STARTED', :now) ON CONFLICT DO NOTHING""")
	int startChange(UUID runId, String stepKey, Instant now);

	/** What the model wrote and what was read. The record of a change stays. */
	@Modifying
	@Transactional
	@Query("DELETE FROM RunStep s WHERE s.key.runId = :runId AND s.kind <> com.claudeduet.persistence.RunStep.Kind.CHANGE")
	void deleteProgressOf(UUID runId);

	@Modifying
	@Transactional
	@Query("""
			DELETE FROM RunStep s WHERE s.kind <> com.claudeduet.persistence.RunStep.Kind.CHANGE
			AND s.key.runId IN (SELECT r.id FROM Run r WHERE r.userId = :userId)""")
	void deleteProgressOfUser(UUID userId);

	/** A read that was still going on can save its step after its run has ended. */
	@Modifying
	@Transactional
	@Query("""
			DELETE FROM RunStep s WHERE s.kind <> com.claudeduet.persistence.RunStep.Kind.CHANGE
			AND s.key.runId IN (SELECT r.id FROM Run r WHERE r.status IS NOT NULL)""")
	void deleteProgressOfEnded();

}
