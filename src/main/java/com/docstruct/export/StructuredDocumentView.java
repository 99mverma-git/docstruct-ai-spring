package com.docstruct.export;

import com.docstruct.common.DocumentStatus;
import com.docstruct.common.DocumentType;
import java.util.List;
import java.util.UUID;

/**
 * The structured document as it leaves the application: returned by the API, exported as JSON
 * or XML, and checked against {@code schemas/structured-document.v1.json}.
 */
public record StructuredDocumentView(
        String schemaVersion,
        UUID documentId,
        String sourceFile,
        DocumentStatus status,
        DocumentType documentType,
        String title,
        String issuer,
        String date,
        String summary,
        Integer pageCount,
        Double textCoverage,
        String extractor,
        String enrichmentMode,
        List<SectionView> sections) {

    public static final String SCHEMA_VERSION = "1.0";
}
