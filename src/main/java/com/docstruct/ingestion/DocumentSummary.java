package com.docstruct.ingestion;

import com.docstruct.common.DocumentStatus;
import com.docstruct.common.DocumentType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One row in the documents list. */
public record DocumentSummary(
        UUID id,
        String filename,
        long sizeBytes,
        DocumentStatus status,
        DocumentType documentType,
        String title,
        Integer pageCount,
        Double textCoverage,
        long componentCount,
        long needsReviewCount,
        List<String> warnings,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt) {
}
