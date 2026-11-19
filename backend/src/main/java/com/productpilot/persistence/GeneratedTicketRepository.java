package com.productpilot.persistence;

import com.productpilot.persistence.Entities.GeneratedTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GeneratedTicketRepository extends JpaRepository<GeneratedTicket, UUID> {
    Optional<GeneratedTicket> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    List<GeneratedTicket> findByPrdIdOrderByCreatedAtAsc(UUID prdId);
}
