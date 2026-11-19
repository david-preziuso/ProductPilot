package com.productpilot.persistence;

import com.productpilot.persistence.Entities.ThemeFeedbackLink;
import com.productpilot.persistence.Entities.ThemeLinkId;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ThemeFeedbackLinkRepository extends JpaRepository<ThemeFeedbackLink, ThemeLinkId> {
    List<ThemeFeedbackLink> findById_ThemeId(UUID themeId);
    List<ThemeFeedbackLink> findById_FeedbackId(UUID feedbackId);
}
