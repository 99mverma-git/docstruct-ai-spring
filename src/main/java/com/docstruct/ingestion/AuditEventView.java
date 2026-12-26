package com.docstruct.ingestion;

import java.time.Instant;
import java.util.UUID;

/** An audit trail entry as returned by the API. */
public record AuditEventView(UUID id, UUID componentId, String action, String actor, String details, Instant createdAt) {
}
