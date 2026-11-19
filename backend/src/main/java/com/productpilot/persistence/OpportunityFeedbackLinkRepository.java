package com.productpilot.persistence;

import com.productpilot.persistence.Entities.OpportunityFeedbackLink;
import com.productpilot.persistence.Entities.OpportunityLinkId;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface OpportunityFeedbackLinkRepository extends JpaRepository<OpportunityFeedbackLink, OpportunityLinkId> {
    List<OpportunityFeedbackLink> findById_OpportunityId(UUID opportunityId);
    List<OpportunityFeedbackLink> findById_FeedbackId(UUID feedbackId);
}
