package com.productpilot.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface WorkspaceRepository extends JpaRepository<Entities.Workspace, UUID> {
    Optional<Entities.Workspace> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
