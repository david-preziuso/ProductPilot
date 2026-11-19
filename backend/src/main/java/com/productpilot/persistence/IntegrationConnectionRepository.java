package com.productpilot.persistence;

import com.productpilot.domain.Domain.IntegrationProvider;
import com.productpilot.persistence.Entities.IntegrationConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IntegrationConnectionRepository extends JpaRepository<IntegrationConnection, UUID> {
    List<IntegrationConnection> findByWorkspaceId(UUID workspaceId);
    Optional<IntegrationConnection> findByWorkspaceIdAndProvider(UUID workspaceId, IntegrationProvider provider);
}
