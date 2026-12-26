package com.docstruct.ingestion;

import com.docstruct.common.DocStructProperties;
import com.docstruct.common.ReviewStatus;
import com.docstruct.enrichment.ComponentLabel;
import com.docstruct.enrichment.DocumentEnricher;
import com.docstruct.enrichment.EnrichmentResult;
import com.docstruct.export.ComponentView;
import com.docstruct.export.SectionView;
import com.docstruct.export.StructuredDocumentView;
import com.docstruct.extraction.DocumentExtractor;
import com.docstruct.extraction.ExtractedLayout;
import com.docstruct.structuring.DraftComponent;
import com.docstruct.structuring.DraftDocument;
import com.docstruct.structuring.DraftSection;
import com.docstruct.structuring.StructureBuilder;
import com.docstruct.storage.DocumentEntity;
import com.docstruct.storage.DocumentRepository;
import com.docstruct.storage.SimilarComponentService;
import com.docstruct.validation.ValidationReport;
import com.docstruct.validation.ValidationService;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs one document through every stage:
 * <pre>
 *   extract layout → build structure (rules) → enrich (rules or LLM) → validate → save → embeddings (optional)
 * </pre>
 * The slow stages (extraction, LLM calls) run outside any database transaction; only the final
 * save is transactional, in {@link ProcessingResultWriter}. Any failure marks the document FAILED
 * with the error message instead of losing it.
 */
@Service
public class ProcessingPipeline {

    private static final Logger log = LoggerFactory.getLogger(ProcessingPipeline.class);

    private final DocumentRepository documents;
    private final DocumentExtractor extractor;
    private final StructureBuilder structureBuilder;
    private final DocumentEnricher enricher;
    private final ValidationService validation;
    private final ProcessingResultWriter writer;
    private final SimilarComponentService similarComponents;
    private final double confidenceThreshold;

    public ProcessingPipeline(DocumentRepository documents, DocumentExtractor extractor, StructureBuilder structureBuilder,
            DocumentEnricher enricher, ValidationService validation, ProcessingResultWriter writer,
            SimilarComponentService similarComponents, DocStructProperties properties) {
        this.documents = documents;
        this.extractor = extractor;
        this.structureBuilder = structureBuilder;
        this.enricher = enricher;
        this.validation = validation;
        this.writer = writer;
        this.similarComponents = similarComponents;
        this.confidenceThreshold = properties.review().confidenceThreshold();
    }

    public void process(UUID documentId) {
        DocumentEntity document = documents.findById(documentId).orElse(null);
        if (document == null) {
            log.warn("Document {} no longer exists, skipping", documentId);
            return;
        }
        writer.markProcessing(documentId);
        try {
            ExtractedLayout layout = extractor.extract(Path.of(document.getStoragePath()), document.getOriginalFilename());
            DraftDocument draft = structureBuilder.build(layout);
            EnrichmentResult enrichment = enricher.enrich(draft);
            StructuredDocumentView result = assemble(document, layout, draft, enrichment);
            ValidationReport report = validation.validate(result, draft.sourceText());
            var saved = writer.saveResult(documentId, result, report, extractor.name(), enrichment.mode());
            // Embeddings call an external model, so they are added after the save has committed.
            similarComponents.storeEmbeddings(saved);
        } catch (RuntimeException e) {
            log.error("Processing of document {} failed", documentId, e);
            writer.markFailed(documentId, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    /** Combines the draft structure with the enrichment labels and gives every section and component an id. */
    StructuredDocumentView assemble(DocumentEntity document, ExtractedLayout layout, DraftDocument draft, EnrichmentResult enrichment) {
        List<SectionView> sections = new ArrayList<>();
        int index = 0;
        for (DraftSection section : draft.sections()) {
            List<ComponentView> components = new ArrayList<>();
            for (DraftComponent component : section.components()) {
                ComponentLabel label = enrichment.labels().get(index++);
                ReviewStatus review = label.confidence() < confidenceThreshold ? ReviewStatus.NEEDS_REVIEW : ReviewStatus.AUTO_ACCEPTED;
                components.add(new ComponentView(UUID.randomUUID(), label.type(), component.content(), component.tableRows(),
                        component.page(), label.confidence(), label.tags(), review));
            }
            sections.add(new SectionView(UUID.randomUUID(), section.level(), section.heading(), components));
        }
        var metadata = enrichment.metadata();
        return new StructuredDocumentView(
                StructuredDocumentView.SCHEMA_VERSION,
                document.getId(),
                document.getOriginalFilename(),
                null,
                metadata.documentType(),
                metadata.title() != null ? metadata.title() : draft.title(),
                metadata.issuer(),
                metadata.date(),
                metadata.summary(),
                layout.pageCount(),
                null,
                extractor.name(),
                enrichment.mode(),
                sections);
    }
}
