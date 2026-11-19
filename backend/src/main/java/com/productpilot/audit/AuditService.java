package com.productpilot.audit;

import com.productpilot.persistence.AuditEventRepository;
import com.productpilot.persistence.Entities.AuditEvent;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditEventRepository events;

    public AuditService(AuditEventRepository events) {
        this.events = events;
    }

    public void record(UUID workspaceId, UUID actorId, String action, String entityType, UUID entityId, Map<String, Object> metadata) {
        AuditEvent event = new AuditEvent();
        event.workspaceId = workspaceId;
        event.actorId = actorId;
        event.action = action;
        event.entityType = entityType;
        event.entityId = entityId;
        event.metadata = metadata == null ? Map.of() : metadata;
        events.save(event);
    }
}
