package com.productpilot.persistence;

import com.productpilot.domain.Domain.RoadmapStatus;
import com.productpilot.persistence.Entities.RoadmapItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoadmapItemRepository extends JpaRepository<RoadmapItem, UUID> {
    List<RoadmapItem> findByWorkspaceIdOrderByPositionAsc(UUID workspaceId);
    Optional<RoadmapItem> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    Optional<RoadmapItem> findByOpportunityId(UUID opportunityId);
    List<RoadmapItem> findByWorkspaceIdAndStatusOrderByPositionAsc(UUID workspaceId, RoadmapStatus status);
}
