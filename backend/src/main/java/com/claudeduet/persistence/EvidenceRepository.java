package com.claudeduet.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidenceRepository extends JpaRepository<Evidence, Evidence.Key> {

	/** The rows of all these runs, in the order in which each reply names them. */
	List<Evidence> findByKeyRunIdInOrderByKeyPosition(Collection<UUID> runIds);

}
