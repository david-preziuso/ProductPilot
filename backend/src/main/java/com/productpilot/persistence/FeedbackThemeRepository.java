package com.productpilot.persistence;

import com.productpilot.persistence.Entities.FeedbackTheme;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedbackThemeRepository extends JpaRepository<FeedbackTheme, UUID> {
    List<FeedbackTheme> findByWorkspaceIdOrderByUpdatedAtDesc(UUID workspaceId);
    Optional<FeedbackTheme> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
}
