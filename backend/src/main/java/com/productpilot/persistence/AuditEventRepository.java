package com.productpilot.persistence;

import com.productpilot.persistence.Entities.AuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {
    List<AuditEvent> findByWorkspaceIdAndEntityTypeAndEntityIdOrderByCreatedAtAsc(UUID workspaceId, String entityType, UUID entityId);
    List<AuditEvent> findTop20ByWorkspaceIdOrderByCreatedAtDesc(UUID workspaceId);
}
