package com.docstruct.storage;

import com.docstruct.common.ComponentType;
import java.util.UUID;

/**
 * A component from another document that resembles the one asked about.
 *
 * @param score  similarity from 0.0 to 1.0
 * @param method "embedding" (meaning, needs an embedding model) or "text" (pg_trgm text similarity)
 */
public record SimilarComponent(UUID componentId, UUID documentId, String documentTitle, ComponentType type,
        String content, double score, String method) {
}
