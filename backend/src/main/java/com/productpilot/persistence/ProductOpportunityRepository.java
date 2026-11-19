package com.productpilot.persistence;

import com.productpilot.persistence.Entities.ProductOpportunity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductOpportunityRepository extends JpaRepository<ProductOpportunity, UUID> {
    List<ProductOpportunity> findByWorkspaceIdOrderByPriorityScoreDesc(UUID workspaceId);
    Optional<ProductOpportunity> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
}
