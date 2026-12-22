package com.productpilot.persistence;

import com.productpilot.persistence.Entities.GeneratedTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GeneratedTicketRepository extends JpaRepository<GeneratedTicket, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<GeneratedTicket> findLockedByIdAndWorkspaceId(UUID id, UUID workspaceId);
    Optional<GeneratedTicket> findByIdAndWorkspaceId(UUID id, UUID workspaceId);
    List<GeneratedTicket> findByPrdIdOrderByCreatedAtAsc(UUID prdId);
}
