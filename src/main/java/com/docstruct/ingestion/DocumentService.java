package com.docstruct.ingestion;

import com.docstruct.common.DocumentStatus;
import com.docstruct.common.NotFoundException;
import com.docstruct.common.ReviewStatus;
import com.docstruct.common.UnsupportedDocumentException;
import com.docstruct.storage.AuditEventRepository;
import com.docstruct.storage.AuditService;
import com.docstruct.storage.ComponentRepository;
import com.docstruct.storage.DocumentEntity;
import com.docstruct.storage.DocumentRepository;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Upload, list, reprocess and delete documents. */
@Service
public class DocumentService {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("pdf", "docx");

    private final DocumentRepository documents;
    private final ComponentRepository components;
    private final AuditEventRepository auditEvents;
    private final AuditService audit;
    private final FileStorage storage;
    private final DocumentQueue queue;

    public DocumentService(DocumentRepository documents, ComponentRepository components, AuditEventRepository auditEvents,
            AuditService audit, FileStorage storage, DocumentQueue queue) {
        this.documents = documents;
        this.components = components;
        this.auditEvents = auditEvents;
        this.audit = audit;
        this.storage = storage;
        this.queue = queue;
    }

    /**
     * Saves the file, records the document as PENDING and queues it on Kafka. This method is
     * deliberately not one transaction: the database row must be committed before the Kafka
     * message is sent, otherwise a fast worker could look for a row that is not visible yet.
     */
    public DocumentSummary upload(MultipartFile file, String actor) {
        String filename = file.getOriginalFilename() == null ? "document" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String extension = extension(filename);
        if (file.isEmpty()) {
            throw new UnsupportedDocumentException("The uploaded file is empty.");
        }
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new UnsupportedDocumentException("Unsupported file type '" + extension + "'. Upload a PDF or DOCX file.");
        }

        UUID id = UUID.randomUUID();
        Path stored;
        try (InputStream content = file.getInputStream()) {
            stored = storage.save(id, extension, content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
        DocumentEntity document = documents.save(new DocumentEntity(id, filename, file.getContentType(), file.getSize(), stored.toString()));
        audit.record(id, null, "UPLOADED", actor, filename + " (" + file.getSize() + " bytes)");
        queue.enqueue(id);
        return summary(document);
    }

    @Transactional(readOnly = true)
    public List<DocumentSummary> list() {
        return documents.findAllByOrderByCreatedAtDesc().stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public DocumentSummary get(UUID id) {
        return summary(load(id));
    }

    /** Runs the pipeline again, for example after switching to the Azure extractor or the LLM. */
    public DocumentSummary reprocess(UUID id, String actor) {
        DocumentEntity document = load(id);
        audit.record(id, null, "REPROCESS_REQUESTED", actor, null);
        queue.enqueue(id);
        return summary(document);
    }

    /** Clears document-level warnings once a reviewer has checked them. Components must be reviewed first. */
    @Transactional
    public DocumentSummary markReviewed(UUID id, String actor) {
        DocumentEntity document = load(id);
        long open = components.countByDocumentIdAndReviewStatus(id, ReviewStatus.NEEDS_REVIEW);
        if (open > 0) {
            throw new IllegalArgumentException(open + " component(s) still need review before the document can be marked reviewed.");
        }
        document.setWarnings(List.of());
        document.setStatus(DocumentStatus.COMPLETED);
        audit.record(id, null, "DOCUMENT_REVIEWED", actor, "Document-level warnings checked and cleared");
        return summary(document);
    }

    @Transactional
    public void delete(UUID id) {
        DocumentEntity document = load(id);
        documents.delete(document);
        storage.delete(document.getStoragePath());
    }

    @Transactional(readOnly = true)
    public List<AuditEventView> auditTrail(UUID id) {
        load(id);
        return auditEvents.findByDocumentIdOrderByCreatedAtAsc(id).stream()
                .map(e -> new AuditEventView(e.getId(), e.getComponentId(), e.getAction(), e.getActor(), e.getDetails(), e.getCreatedAt()))
                .toList();
    }

    DocumentSummary summary(DocumentEntity document) {
        long componentCount = components.countByDocumentId(document.getId());
        long needsReview = components.countByDocumentIdAndReviewStatus(document.getId(), ReviewStatus.NEEDS_REVIEW);
        return new DocumentSummary(document.getId(), document.getOriginalFilename(), document.getSizeBytes(), document.getStatus(),
                document.getDocumentType(), document.getTitle(), document.getPageCount(), document.getTextCoverage(), componentCount,
                needsReview, document.getWarnings(), document.getErrorMessage(), document.getCreatedAt(), document.getUpdatedAt());
    }

    private DocumentEntity load(UUID id) {
        return documents.findById(id).orElseThrow(() -> new NotFoundException("Document " + id + " not found"));
    }

    private static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
