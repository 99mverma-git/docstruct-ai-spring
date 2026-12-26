package com.docstruct.storage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** An entry in the audit trail: who did what to which document or component, and when. */
@Entity
@Table(name = "audit_events")
public class AuditEventEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID documentId;

    private UUID componentId;

    @Column(nullable = false)
    private String action;

    @Column(nullable = false)
    private String actor;

    private String details;

    @Column(nullable = false)
    private Instant createdAt;

    protected AuditEventEntity() {
        // for JPA
    }

    public AuditEventEntity(UUID documentId, UUID componentId, String action, String actor, String details) {
        this.id = UUID.randomUUID();
        this.documentId = documentId;
        this.componentId = componentId;
        this.action = action;
        this.actor = actor;
        this.details = details;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getDocumentId() { return documentId; }
    public UUID getComponentId() { return componentId; }
    public String getAction() { return action; }
    public String getActor() { return actor; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
