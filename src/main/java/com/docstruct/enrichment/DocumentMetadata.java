package com.docstruct.enrichment;

import com.docstruct.common.DocumentType;

/** Document-level facts found during enrichment. Any field may be null when not found. */
public record DocumentMetadata(DocumentType documentType, String title, String issuer, String date, String summary) {
}
