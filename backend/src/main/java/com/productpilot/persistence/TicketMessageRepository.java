package com.productpilot.persistence;

import com.productpilot.persistence.Entities.TicketMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketMessageRepository extends JpaRepository<TicketMessage, UUID> {
    Optional<TicketMessage> findByWorkspaceIdAndExternalMessageId(UUID workspaceId, String externalMessageId);
    Optional<TicketMessage> findFirstByWorkspaceIdAndThreadId(UUID workspaceId, String threadId);
    List<TicketMessage> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);
}
