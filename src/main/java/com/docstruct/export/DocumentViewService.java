package com.docstruct.export;

import com.docstruct.common.NotFoundException;
import com.docstruct.storage.ComponentEntity;
import com.docstruct.storage.ComponentRepository;
import com.docstruct.storage.DocumentEntity;
import com.docstruct.storage.DocumentRepository;
import com.docstruct.storage.SectionEntity;
import com.docstruct.storage.SectionRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads a stored document with its sections and components as a {@link StructuredDocumentView}. */
@Service
public class DocumentViewService {

    private final DocumentRepository documents;
    private final SectionRepository sections;
    private final ComponentRepository components;

    public DocumentViewService(DocumentRepository documents, SectionRepository sections, ComponentRepository components) {
        this.documents = documents;
        this.sections = sections;
        this.components = components;
    }

    @Transactional(readOnly = true)
    public StructuredDocumentView load(UUID documentId) {
        DocumentEntity document = documents.findById(documentId)
                .orElseThrow(() -> new NotFoundException("Document " + documentId + " not found"));

        Map<UUID, List<ComponentView>> bySection = new LinkedHashMap<>();
        for (ComponentEntity component : components.findByDocumentIdOrderByPosition(documentId)) {
            bySection.computeIfAbsent(component.getSectionId(), id -> new ArrayList<>()).add(toView(component));
        }
        List<SectionView> sectionViews = new ArrayList<>();
        for (SectionEntity section : sections.findByDocumentIdOrderByPosition(documentId)) {
            sectionViews.add(new SectionView(section.getId(), section.getLevel(), section.getHeading(),
                    bySection.getOrDefault(section.getId(), List.of())));
        }
        return new StructuredDocumentView(
                StructuredDocumentView.SCHEMA_VERSION,
                document.getId(),
                document.getOriginalFilename(),
                document.getStatus(),
                document.getDocumentType(),
                document.getTitle(),
                document.getIssuer(),
                document.getDocumentDate(),
                document.getSummary(),
                document.getPageCount(),
                document.getTextCoverage(),
                document.getExtractor(),
                document.getEnrichmentMode(),
                sectionViews);
    }

    public static ComponentView toView(ComponentEntity component) {
        return new ComponentView(component.getId(), component.getType(), component.getContent(), component.getTableRows(),
                component.getPageNumber(), component.getConfidence(), component.getTags(), component.getReviewStatus());
    }
}
