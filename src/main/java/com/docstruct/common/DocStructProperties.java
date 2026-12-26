package com.docstruct.common;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * All application settings under the {@code docstruct.*} prefix in application.yml, bound to a
 * typed record so the rest of the code never reads raw property strings.
 */
@ConfigurationProperties(prefix = "docstruct")
public record DocStructProperties(
        Storage storage,
        Extraction extraction,
        Enrichment enrichment,
        Embeddings embeddings,
        Review review,
        Messaging messaging) {

    /** Where uploaded files are saved. */
    public record Storage(String directory) {
    }

    /** Which extractor reads the document layout: "local" (PDFBox/POI) or "azure". */
    public record Extraction(String provider, Azure azure) {
    }

    /** Azure AI Document Intelligence connection. */
    public record Azure(String endpoint, String key, String model) {
    }

    /** Which enricher classifies components: "rules" or "llm". */
    public record Enrichment(String provider, int batchSize) {
    }

    /** Whether to store an embedding per component (needs an embedding model). */
    public record Embeddings(boolean enabled) {
    }

    /** When a component or document is sent to human review. */
    public record Review(double confidenceThreshold, double minTextCoverage) {
    }

    /** Kafka topic that carries uploaded document ids to the processing worker. */
    public record Messaging(String uploadedTopic) {
    }
}
