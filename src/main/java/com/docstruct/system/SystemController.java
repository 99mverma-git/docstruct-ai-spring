package com.docstruct.system;

import com.docstruct.common.DocStructProperties;
import com.docstruct.enrichment.DocumentEnricher;
import com.docstruct.enrichment.LlmEnricher;
import com.docstruct.extraction.DocumentExtractor;
import com.docstruct.storage.SimilarComponentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells the UI how the pipeline is configured, so the dashboard can show it. */
@RestController
public class SystemController {

    /** Current pipeline settings. */
    public record PipelineConfig(String extractor, String enrichment, String similarSearch, double confidenceThreshold,
            double minTextCoverage) {
    }

    private final DocumentExtractor extractor;
    private final DocumentEnricher enricher;
    private final SimilarComponentService similarComponents;
    private final DocStructProperties properties;

    public SystemController(DocumentExtractor extractor, DocumentEnricher enricher, SimilarComponentService similarComponents,
            DocStructProperties properties) {
        this.extractor = extractor;
        this.enricher = enricher;
        this.similarComponents = similarComponents;
        this.properties = properties;
    }

    @GetMapping("/api/system/config")
    PipelineConfig config() {
        return new PipelineConfig(
                extractor.name(),
                enricher instanceof LlmEnricher ? "llm (Spring AI)" : "rules",
                similarComponents.embeddingsActive() ? "embeddings (pgvector)" : "text similarity (pg_trgm)",
                properties.review().confidenceThreshold(),
                properties.review().minTextCoverage());
    }
}
