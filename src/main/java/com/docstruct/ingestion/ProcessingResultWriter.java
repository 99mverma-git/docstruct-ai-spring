package com.docstruct.ingestion;

import com.docstruct.common.DocStructProperties;
import com.docstruct.common.DocumentStatus;
import com.docstruct.common.ReviewStatus;
import com.docstruct.common.TextUtils;
import com.docstruct.export.ComponentView;
import com.docstruct.export.SectionView;
import com.docstruct.export.StructuredDocumentView;
import com.docstruct.storage.AuditService;
import com.docstruct.storage.ComponentEntity;
import com.docstruct.storage.ComponentRepository;
import com.docstruct.storage.DocumentEntity;
import com.docstruct.storage.DocumentRepository;
import com.docstruct.storage.SectionEntity;
import com.docstruct.storage.SectionRepository;
import com.docstruct.validation.ValidationReport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saves pipeline results. Each method is one database transaction. */
@Service
public class ProcessingResultWriter {

    private final DocumentRepository documents;
    private final SectionRepository sections;
    private final ComponentRepository components;
    private final AuditService audit;
    private final double minTextCoverage;

    public ProcessingResultWriter(DocumentRepository documents, SectionRepository sections, ComponentRepository components,
            AuditService audit, DocStructProperties properties) {
        this.documents = documents;
        this.sections = sections;
        this.components = components;
        this.audit = audit;
        this.minTextCoverage = properties.review().minTextCoverage();
    }

    @Transactional
    public void markProcessing(UUID documentId) {
        DocumentEntity document = load(documentId);
        document.setStatus(DocumentStatus.PROCESSING);
        document.setErrorMessage(null);
    }

    @Transactional
    public void markFailed(UUID documentId, String error) {
        DocumentEntity document = load(documentId);
        document.setStatus(DocumentStatus.FAILED);
        document.setErrorMessage(TextUtils.truncate(error, 1000));
        audit.record(documentId, null, "PROCESSING_FAILED", AuditService.SYSTEM_ACTOR, TextUtils.truncate(error, 500));
    }

    /**
     * Replaces any earlier result (when reprocessing), saves sections and components, sets the
     * document's metadata and decides its status:
     * <ul>
     *   <li>schema errors or text coverage below the minimum → document warning, NEEDS_REVIEW</li>
     *   <li>any component below the confidence threshold → NEEDS_REVIEW</li>
     *   <li>otherwise → COMPLETED</li>
     * </ul>
     *
     * @return the saved components, so embeddings can be added after the transaction commits
     */
    @Transactional
    public List<ComponentEntity> saveResult(UUID documentId, StructuredDocumentView result, ValidationReport report, String extractor, String enrichmentMode) {
        DocumentEntity document = load(documentId);
        components.deleteByDocumentId(documentId);
        sections.deleteByDocumentId(documentId);
        components.flush();

        List<ComponentEntity> savedComponents = new ArrayList<>();
        int sectionPosition = 0;
        int componentPosition = 0;
        long needsReview = 0;
        for (SectionView section : result.sections()) {
            sections.save(new SectionEntity(section.id(), documentId, sectionPosition++, section.level(), section.heading()));
            for (ComponentView component : section.components()) {
                savedComponents.add(new ComponentEntity(component.id(), documentId, section.id(), componentPosition++, component.type(),
                        component.content(), component.tableRows(), component.page(), component.confidence(), component.tags(),
                        component.reviewStatus()));
                if (component.reviewStatus() == ReviewStatus.NEEDS_REVIEW) {
                    needsReview++;
                }
            }
        }
        components.saveAll(savedComponents);

        List<String> warnings = new ArrayList<>();
        if (!report.schemaValid()) {
            warnings.add("Schema validation failed: " + String.join("; ", report.schemaErrors()));
        }
        if (report.textCoverage() < minTextCoverage) {
            warnings.add(String.format("Only %.1f%% of the source text is in the structured output (minimum %.0f%%)",
                    report.textCoverage() * 100, minTextCoverage * 100));
        }

        document.setDocumentType(result.documentType());
        document.setTitle(result.title());
        document.setIssuer(result.issuer());
        document.setDocumentDate(result.date());
        document.setSummary(result.summary());
        document.setPageCount(result.pageCount());
        document.setTextCoverage(report.textCoverage());
        document.setExtractor(extractor);
        document.setEnrichmentMode(enrichmentMode);
        document.setWarnings(warnings);
        document.setStatus(needsReview > 0 || !warnings.isEmpty() ? DocumentStatus.NEEDS_REVIEW : DocumentStatus.COMPLETED);

        audit.record(documentId, null, "PROCESSED", AuditService.SYSTEM_ACTOR, String.format(
                "%d sections, %d components, %d need review, text coverage %.1f%%, extractor: %s, enrichment: %s",
                result.sections().size(), savedComponents.size(), needsReview, report.textCoverage() * 100, extractor, enrichmentMode));
        for (String warning : warnings) {
            audit.record(documentId, null, "WARNING", AuditService.SYSTEM_ACTOR, warning);
        }
        return savedComponents;
    }

    private DocumentEntity load(UUID documentId) {
        return documents.findById(documentId).orElseThrow(() -> new IllegalStateException("Document " + documentId + " not found"));
    }
}
