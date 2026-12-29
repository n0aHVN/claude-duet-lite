package com.claudeduet.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpanRepository extends JpaRepository<Span, UUID> {

	List<Span> findByRunIdOrderByCreatedAt(UUID runId);

	/** How the workers of these runs ended, oldest first. */
	@Query("SELECT s FROM Span s WHERE s.type = 'WORKER' AND s.runId IN :runs ORDER BY s.createdAt")
	List<Span> findWorkers(Collection<UUID> runs);

}
