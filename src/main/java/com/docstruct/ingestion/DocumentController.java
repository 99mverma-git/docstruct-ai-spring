package com.docstruct.ingestion;

import com.docstruct.export.DocumentViewService;
import com.docstruct.export.StructuredDocumentView;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Document endpoints. The person acting is read from the {@code X-User} header for the audit
 * trail (until login is added, the UI sends a name you choose).
 */
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    static final String USER_HEADER = "X-User";
    static final String DEFAULT_USER = "anonymous";

    private final DocumentService documentService;
    private final DocumentViewService viewService;

    public DocumentController(DocumentService documentService, DocumentViewService viewService) {
        this.documentService = documentService;
        this.viewService = viewService;
    }

    /** Upload a PDF or DOCX. Returns 202 Accepted: the file is saved and queued, processing happens in the background. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    DocumentSummary upload(@RequestParam("file") MultipartFile file,
            @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return documentService.upload(file, user);
    }

    @GetMapping
    List<DocumentSummary> list() {
        return documentService.list();
    }

    /** The full structured document: metadata, sections and components. */
    @GetMapping("/{id}")
    StructuredDocumentView get(@PathVariable UUID id) {
        return viewService.load(id);
    }

    @GetMapping("/{id}/summary")
    DocumentSummary summary(@PathVariable UUID id) {
        return documentService.get(id);
    }

    @PostMapping("/{id}/reprocess")
    @ResponseStatus(HttpStatus.ACCEPTED)
    DocumentSummary reprocess(@PathVariable UUID id, @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return documentService.reprocess(id, user);
    }

    @PostMapping("/{id}/mark-reviewed")
    DocumentSummary markReviewed(@PathVariable UUID id, @RequestHeader(value = USER_HEADER, defaultValue = DEFAULT_USER) String user) {
        return documentService.markReviewed(id, user);
    }

    @GetMapping("/{id}/audit")
    List<AuditEventView> audit(@PathVariable UUID id) {
        return documentService.auditTrail(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        documentService.delete(id);
    }
}
