package com.productpilot.persistence;

import com.productpilot.domain.Domain.TicketStatus;
import com.productpilot.persistence.Entities.SupportTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, UUID> {
    Optional<SupportTicket> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    List<SupportTicket> findByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
    List<SupportTicket> findByWorkspaceIdAndCustomerIdOrderByCreatedAtDesc(UUID workspaceId, UUID customerId);
    List<SupportTicket> findByFeedbackId(UUID feedbackId);
    long countByWorkspaceIdAndStatusIn(UUID workspaceId, Collection<TicketStatus> statuses);
}
