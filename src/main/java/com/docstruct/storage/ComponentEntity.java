package com.docstruct.storage;

import com.docstruct.common.ComponentType;
import com.docstruct.common.ReviewStatus;
import com.docstruct.common.TextUtils;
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

/**
 * One structured component (paragraph, table, disclaimer ...). The {@code embedding} column is
 * not mapped here; it is written and searched with SQL in {@link SimilarComponentService}.
 */
@Entity
@Table(name = "components")
public class ComponentEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID documentId;

    @Column(nullable = false)
    private UUID sectionId;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ComponentType type;

    @Column(nullable = false)
    private String content;

    @Convert(converter = JsonColumnConverters.TableRowsConverter.class)
    @Column(name = "table_json")
    private List<List<String>> tableRows;

    private Integer pageNumber;

    @Column(nullable = false)
    private double confidence;

    @Convert(converter = JsonColumnConverters.TagsConverter.class)
    private List<String> tags;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReviewStatus reviewStatus;

    @Column(nullable = false)
    private String contentHash;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected ComponentEntity() {
        // for JPA
    }

    public ComponentEntity(UUID id, UUID documentId, UUID sectionId, int position, ComponentType type, String content,
            List<List<String>> tableRows, Integer pageNumber, double confidence, List<String> tags,
            ReviewStatus reviewStatus) {
        this.id = id;
        this.documentId = documentId;
        this.sectionId = sectionId;
        this.position = position;
        this.type = type;
        this.content = content;
        this.tableRows = tableRows;
        this.pageNumber = pageNumber;
        this.confidence = confidence;
        this.tags = tags;
        this.reviewStatus = reviewStatus;
        this.contentHash = TextUtils.contentHash(content);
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

    /** Applies a reviewer's correction and keeps the content hash in step with the content. */
    public void correct(ComponentType newType, String newContent, List<String> newTags) {
        this.type = newType;
        this.content = newContent;
        this.tags = newTags;
        this.contentHash = TextUtils.contentHash(newContent);
        this.reviewStatus = ReviewStatus.CORRECTED;
    }

    public void approve() {
        this.reviewStatus = ReviewStatus.APPROVED;
    }

    public UUID getId() { return id; }
    public UUID getDocumentId() { return documentId; }
    public UUID getSectionId() { return sectionId; }
    public int getPosition() { return position; }
    public ComponentType getType() { return type; }
    public String getContent() { return content; }
    public List<List<String>> getTableRows() { return tableRows; }
    public Integer getPageNumber() { return pageNumber; }
    public double getConfidence() { return confidence; }
    public List<String> getTags() { return tags == null ? List.of() : tags; }
    public ReviewStatus getReviewStatus() { return reviewStatus; }
    public String getContentHash() { return contentHash; }
}
