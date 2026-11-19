package com.productpilot.persistence;

import com.productpilot.persistence.Entities.RoadmapHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface RoadmapHistoryRepository extends JpaRepository<RoadmapHistory, UUID> {
    List<RoadmapHistory> findByRoadmapItemIdOrderByCreatedAtAsc(UUID roadmapItemId);
}
