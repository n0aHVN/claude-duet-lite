package com.claudeduet.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpanRepository extends JpaRepository<Span, UUID> {

	List<Span> findByRunIdOrderByCreatedAt(UUID runId);

}
