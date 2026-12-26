package com.docstruct;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentStatus;
import com.docstruct.common.DocumentType;
import com.docstruct.export.ComponentView;
import com.docstruct.export.DocumentViewService;
import com.docstruct.export.StructuredDocumentView;
import com.docstruct.export.XmlExporter;
import com.docstruct.ingestion.AuditEventView;
import com.docstruct.ingestion.DocumentService;
import com.docstruct.ingestion.DocumentSummary;
import com.docstruct.review.ReviewItem;
import com.docstruct.review.ReviewService;
import com.docstruct.storage.SimilarComponent;
import com.docstruct.storage.SimilarComponentService;
import com.docstruct.validation.SchemaValidator;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;

/**
 * End to end through the real pipeline: upload → Kafka → extraction → structuring → enrichment
 * → validation → PostgreSQL, then review, export and similar search.
 */
@SpringBootTest(properties = "docstruct.storage.directory=target/test-uploads")
@Import(TestcontainersConfiguration.class)
class DocumentPipelineIntegrationTest {

    @Autowired
    DocumentService documentService;

    @Autowired
    DocumentViewService viewService;

    @Autowired
    ReviewService reviewService;

    @Autowired
    SimilarComponentService similarComponents;

    @Autowired
    SchemaValidator schemaValidator;

    @Autowired
    XmlExporter xmlExporter;

    @Test
    void wordCircularIsStructuredReviewedAndExported() throws Exception {
        UUID id = upload("sample-regulatory-circular.docx");
        DocumentSummary processed = awaitProcessed(id);

        StructuredDocumentView document = viewService.load(id);
        assertThat(document.title()).isEqualTo("Master Direction on Customer Due Diligence (Sample)");
        assertThat(document.documentType()).isEqualTo(DocumentType.REGULATORY_CIRCULAR);
        assertThat(document.textCoverage()).isGreaterThanOrEqualTo(0.95);
        assertThat(document.sections()).extracting(s -> s.heading())
                .contains("1. Introduction", "2. Definitions", "3. Requirements", "3.1 Penalties", "4. Review periods", "5. Risks");
        List<ComponentType> types = document.sections().stream().flatMap(s -> s.components().stream()).map(ComponentView::type).toList();
        assertThat(types).contains(ComponentType.DEFINITION, ComponentType.LIST, ComponentType.TABLE, ComponentType.RISK_STATEMENT);
        assertThat(schemaValidator.validate(document)).isEmpty();

        // The ambiguous disclaimer goes to review; approving everything completes the document.
        assertThat(processed.status()).isEqualTo(DocumentStatus.NEEDS_REVIEW);
        List<ReviewItem> queue = reviewService.queue().stream().filter(item -> item.documentId().equals(id)).toList();
        assertThat(queue).isNotEmpty();
        queue.forEach(item -> reviewService.approve(item.component().id(), "test-reviewer"));
        assertThat(documentService.get(id).status()).isEqualTo(DocumentStatus.COMPLETED);

        List<AuditEventView> audit = documentService.auditTrail(id);
        assertThat(audit).extracting(AuditEventView::action).contains("UPLOADED", "PROCESSED", "COMPONENT_APPROVED", "DOCUMENT_COMPLETED");
        assertThat(audit).filteredOn(e -> e.action().equals("COMPONENT_APPROVED")).allMatch(e -> e.actor().equals("test-reviewer"));

        String xml = xmlExporter.toXml(viewService.load(id));
        assertThat(xml).contains("<heading>2. Definitions</heading>", "type=\"TABLE\"", "<cell>Politically exposed person</cell>");
    }

    @Test
    void pdfFactsheetIsStructured() throws Exception {
        UUID id = upload("sample-fund-factsheet.pdf");
        awaitProcessed(id);

        StructuredDocumentView document = viewService.load(id);
        assertThat(document.title()).isEqualTo("Acme Equity Growth Fund (Sample)");
        assertThat(document.documentType()).isEqualTo(DocumentType.FUND_FACTSHEET);
        assertThat(document.pageCount()).isEqualTo(2);
        assertThat(document.sections()).extracting(s -> s.heading()).contains("Fund Overview", "Key Facts", "Risk Factors", "Disclaimer");
        List<ComponentView> components = document.sections().stream().flatMap(s -> s.components().stream()).toList();
        assertThat(components).anyMatch(c -> c.type() == ComponentType.DISCLAIMER);
        assertThat(components).anyMatch(c -> c.type() == ComponentType.LIST && c.content().contains("Total expense ratio"));
        assertThat(components).anyMatch(c -> c.tags().contains("topic:expense-ratio"));
    }

    @Test
    void identicalComponentsInAnotherDocumentAreFoundAsSimilar() throws Exception {
        UUID first = upload("sample-regulatory-circular.docx");
        UUID second = upload("sample-regulatory-circular.docx");
        awaitProcessed(first);
        awaitProcessed(second);

        ComponentView definition = viewService.load(first).sections().stream().flatMap(s -> s.components().stream())
                .filter(c -> c.type() == ComponentType.DEFINITION).findFirst().orElseThrow();

        List<SimilarComponent> similar = similarComponents.findSimilar(definition.id());
        assertThat(similar).isNotEmpty();
        assertThat(similar.getFirst().method()).isEqualTo("text");
        assertThat(similar.getFirst().score()).isGreaterThan(0.9);
        assertThat(similar).noneMatch(s -> s.documentId().equals(first));
    }

    private UUID upload(String sample) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/samples/" + sample)) {
            MockMultipartFile file = new MockMultipartFile("file", sample, "application/octet-stream", in);
            return documentService.upload(file, "test-user").id();
        }
    }

    private DocumentSummary awaitProcessed(UUID id) {
        DocumentSummary summary = await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
                .until(() -> documentService.get(id),
                        s -> s.status() == DocumentStatus.COMPLETED || s.status() == DocumentStatus.NEEDS_REVIEW
                                || s.status() == DocumentStatus.FAILED);
        assertThat(summary.status()).as("processing failed: %s", summary.errorMessage()).isNotEqualTo(DocumentStatus.FAILED);
        return summary;
    }
}
