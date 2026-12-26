package com.docstruct.storage;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes audit trail entries. Every state change in the pipeline and in review goes through here. */
@Service
public class AuditService {

    public static final String SYSTEM_ACTOR = "system";

    private final AuditEventRepository auditEvents;

    public AuditService(AuditEventRepository auditEvents) {
        this.auditEvents = auditEvents;
    }

    @Transactional
    public void record(UUID documentId, UUID componentId, String action, String actor, String details) {
        auditEvents.save(new AuditEventEntity(documentId, componentId, action, actor, details));
    }
}
