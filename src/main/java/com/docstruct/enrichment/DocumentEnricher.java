package com.docstruct.enrichment;

import com.docstruct.structuring.DraftDocument;

/**
 * Adds meaning to the structure: refines component types (disclaimer, definition, risk
 * statement, requirement), adds metadata tags, and finds the document type, issuer, date and a
 * summary. Chosen with {@code docstruct.enrichment.provider}: "rules" or "llm".
 */
public interface DocumentEnricher {

    EnrichmentResult enrich(DraftDocument document);
}
