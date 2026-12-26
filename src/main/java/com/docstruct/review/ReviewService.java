package com.docstruct.review;

import com.docstruct.common.DocumentStatus;
import com.docstruct.common.NotFoundException;
import com.docstruct.common.ReviewStatus;
import com.docstruct.export.ComponentView;
import com.docstruct.export.DocumentViewService;
import com.docstruct.storage.AuditService;
import com.docstruct.storage.ComponentEntity;
import com.docstruct.storage.ComponentRepository;
import com.docstruct.storage.DocumentEntity;
import com.docstruct.storage.DocumentRepository;
import com.docstruct.storage.SectionEntity;
import com.docstruct.storage.SectionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Human review: approve or correct low-confidence components. Every action is written to the
 * audit trail with who did it and what changed. When a document has no components left to
 * review and no document-level warnings, it becomes COMPLETED.
 */
@Service
public class ReviewService {

    private final ComponentRepository components;
    private final SectionRepository sections;
    private final DocumentRepository documents;
    private final AuditService audit;

    public ReviewService(ComponentRepository components, SectionRepository sections, DocumentRepository documents, AuditService audit) {
        this.components = components;
        this.sections = sections;
        this.documents = documents;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<ReviewItem> queue() {
        List<ReviewItem> items = new ArrayList<>();
        for (ComponentEntity component : components.findByReviewStatusOrderByCreatedAtAsc(ReviewStatus.NEEDS_REVIEW)) {
            DocumentEntity document = documents.findById(component.getDocumentId()).orElse(null);
            SectionEntity section = sections.findById(component.getSectionId()).orElse(null);
            String title = document == null ? null : (document.getTitle() != null ? document.getTitle() : document.getOriginalFilename());
            items.add(new ReviewItem(component.getDocumentId(), title, section == null ? null : section.getHeading(),
                    DocumentViewService.toView(component)));
        }
        return items;
    }

    @Transactional
    public ComponentView approve(UUID componentId, String actor) {
        ComponentEntity component = load(componentId);
        component.approve();
        audit.record(component.getDocumentId(), componentId, "COMPONENT_APPROVED", actor,
                "Approved as " + component.getType() + " (confidence " + component.getConfidence() + ")");
        completeDocumentIfDone(component.getDocumentId(), actor);
        return DocumentViewService.toView(component);
    }

    @Transactional
    public ComponentView correct(UUID componentId, ComponentCorrection correction, String actor) {
        ComponentEntity component = load(componentId);
        List<String> changes = new ArrayList<>();
        if (component.getType() != correction.type()) {
            changes.add("type " + component.getType() + " → " + correction.type());
        }
        if (!component.getContent().equals(correction.content().trim())) {
            changes.add("content edited");
        }
        if (!component.getTags().equals(correction.tags())) {
            changes.add("tags " + component.getTags() + " → " + correction.tags());
        }
        component.correct(correction.type(), correction.content().trim(), List.copyOf(correction.tags()));
        audit.record(component.getDocumentId(), componentId, "COMPONENT_CORRECTED", actor,
                changes.isEmpty() ? "Saved without changes" : String.join("; ", changes));
        completeDocumentIfDone(component.getDocumentId(), actor);
        return DocumentViewService.toView(component);
    }

    private void completeDocumentIfDone(UUID documentId, String actor) {
        components.flush();
        DocumentEntity document = documents.findById(documentId).orElse(null);
        if (document == null || document.getStatus() != DocumentStatus.NEEDS_REVIEW) {
            return;
        }
        boolean componentsDone = components.countByDocumentIdAndReviewStatus(documentId, ReviewStatus.NEEDS_REVIEW) == 0;
        if (componentsDone && document.getWarnings().isEmpty()) {
            document.setStatus(DocumentStatus.COMPLETED);
            audit.record(documentId, null, "DOCUMENT_COMPLETED", actor, "All components reviewed");
        }
    }

    private ComponentEntity load(UUID componentId) {
        return components.findById(componentId).orElseThrow(() -> new NotFoundException("Component " + componentId + " not found"));
    }
}
