package com.docstruct.storage;

import com.docstruct.common.DocumentStatus;
import com.docstruct.common.DocumentType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An uploaded file and the document-level result of processing it. */
@Entity
@Table(name = "documents")
public class DocumentEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String originalFilename;

    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private String storagePath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DocumentStatus status;

    @Enumerated(EnumType.STRING)
    private DocumentType documentType;

    private String title;
    private String issuer;
    private String documentDate;
    private String summary;
    private Integer pageCount;
    private Double textCoverage;
    private String extractor;
    private String enrichmentMode;
    private String errorMessage;

    /** Document-level problems for a reviewer: low text coverage, schema errors. */
    @Convert(converter = JsonColumnConverters.TagsConverter.class)
    private List<String> warnings;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected DocumentEntity() {
        // for JPA
    }

    public DocumentEntity(UUID id, String originalFilename, String contentType, long sizeBytes, String storagePath) {
        this.id = id;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storagePath = storagePath;
        this.status = DocumentStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getStoragePath() { return storagePath; }
    public DocumentStatus getStatus() { return status; }
    public DocumentType getDocumentType() { return documentType; }
    public String getTitle() { return title; }
    public String getIssuer() { return issuer; }
    public String getDocumentDate() { return documentDate; }
    public String getSummary() { return summary; }
    public Integer getPageCount() { return pageCount; }
    public Double getTextCoverage() { return textCoverage; }
    public String getExtractor() { return extractor; }
    public String getEnrichmentMode() { return enrichmentMode; }
    public String getErrorMessage() { return errorMessage; }
    public List<String> getWarnings() { return warnings == null ? List.of() : warnings; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setStatus(DocumentStatus status) { this.status = status; }
    public void setDocumentType(DocumentType documentType) { this.documentType = documentType; }
    public void setTitle(String title) { this.title = title; }
    public void setIssuer(String issuer) { this.issuer = issuer; }
    public void setDocumentDate(String documentDate) { this.documentDate = documentDate; }
    public void setSummary(String summary) { this.summary = summary; }
    public void setPageCount(Integer pageCount) { this.pageCount = pageCount; }
    public void setTextCoverage(Double textCoverage) { this.textCoverage = textCoverage; }
    public void setExtractor(String extractor) { this.extractor = extractor; }
    public void setEnrichmentMode(String enrichmentMode) { this.enrichmentMode = enrichmentMode; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }
}
