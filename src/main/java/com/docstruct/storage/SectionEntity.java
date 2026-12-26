package com.docstruct.storage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** A section of a document. Level 0 holds the content before the first heading. */
@Entity
@Table(name = "sections")
public class SectionEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID documentId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private int level;

    private String heading;

    protected SectionEntity() {
        // for JPA
    }

    public SectionEntity(UUID id, UUID documentId, int position, int level, String heading) {
        this.id = id;
        this.documentId = documentId;
        this.position = position;
        this.level = level;
        this.heading = heading;
    }

    public UUID getId() { return id; }
    public UUID getDocumentId() { return documentId; }
    public int getPosition() { return position; }
    public int getLevel() { return level; }
    public String getHeading() { return heading; }
}
