package com.productpilot.persistence;

import com.productpilot.persistence.Entities.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedbackRepository extends JpaRepository<Feedback, UUID>, JpaSpecificationExecutor<Feedback> {
    Optional<Feedback> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    List<Feedback> findByWorkspaceIdAndCustomerId(UUID workspaceId, UUID customerId);
    List<Feedback> findByWorkspaceId(UUID workspaceId);
}
