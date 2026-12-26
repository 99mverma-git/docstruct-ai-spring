package com.docstruct.ingestion;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** The background worker: takes document ids off Kafka and runs the processing pipeline. */
@Component
public class DocumentProcessingListener {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessingListener.class);

    private final ProcessingPipeline pipeline;

    public DocumentProcessingListener(ProcessingPipeline pipeline) {
        this.pipeline = pipeline;
    }

    @KafkaListener(topics = "${docstruct.messaging.uploaded-topic}", groupId = "docstruct-processor")
    void onDocumentUploaded(String documentId) {
        log.info("Processing document {}", documentId);
        pipeline.process(UUID.fromString(documentId));
    }
}
