package com.claudeduet.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EvidencePassageRepository extends JpaRepository<EvidencePassage, EvidencePassage.Key> {

	/** The passages of one source, in the order of the text. */
	List<EvidencePassage> findByKeyRunIdAndKeyPositionOrderByKeyStart(UUID runId, int position);

}
