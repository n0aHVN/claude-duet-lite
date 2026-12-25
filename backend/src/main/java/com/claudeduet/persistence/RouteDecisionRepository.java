package com.claudeduet.persistence;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RouteDecisionRepository extends JpaRepository<RouteDecision, UUID> {

}
