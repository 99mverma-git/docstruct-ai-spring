package com.docstruct.storage;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SectionRepository extends JpaRepository<SectionEntity, UUID> {

    List<SectionEntity> findByDocumentIdOrderByPosition(UUID documentId);

    void deleteByDocumentId(UUID documentId);
}
