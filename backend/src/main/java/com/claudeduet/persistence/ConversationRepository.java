package com.claudeduet.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

	Optional<Conversation> findByIdAndUserId(UUID id, UUID userId);

	Optional<Conversation> findFirstByUserIdOrderByLastMessageAtDesc(UUID userId);

}
