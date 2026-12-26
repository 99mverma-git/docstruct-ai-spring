package com.docstruct.storage;

import com.docstruct.common.ReviewStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComponentRepository extends JpaRepository<ComponentEntity, UUID> {

    List<ComponentEntity> findByDocumentIdOrderByPosition(UUID documentId);

    List<ComponentEntity> findByReviewStatusOrderByCreatedAtAsc(ReviewStatus reviewStatus);

    long countByDocumentIdAndReviewStatus(UUID documentId, ReviewStatus reviewStatus);

    long countByDocumentId(UUID documentId);

    void deleteByDocumentId(UUID documentId);
}
