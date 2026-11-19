package com.productpilot.persistence;

import com.productpilot.persistence.Entities.AiAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, UUID> {
    Optional<AiAnalysis> findByFeedbackId(UUID feedbackId);
}
