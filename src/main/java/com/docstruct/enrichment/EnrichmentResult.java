package com.docstruct.enrichment;

import java.util.List;

/**
 * Output of an enricher.
 *
 * @param metadata document-level facts
 * @param labels   one label per component, in the same order as {@code DraftDocument.allComponents()}
 * @param mode     which enricher produced it, shown in the UI ("rules", "llm", "rules (LLM failed: ...)")
 */
public record EnrichmentResult(DocumentMetadata metadata, List<ComponentLabel> labels, String mode) {
}
