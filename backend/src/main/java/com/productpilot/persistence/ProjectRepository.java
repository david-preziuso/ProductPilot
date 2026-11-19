package com.productpilot.persistence;

import com.productpilot.persistence.Entities.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    List<Project> findByWorkspaceId(UUID workspaceId);
    Optional<Project> findByPublicId(String publicId);
    Optional<Project> findFirstByWorkspaceId(UUID workspaceId);
}
