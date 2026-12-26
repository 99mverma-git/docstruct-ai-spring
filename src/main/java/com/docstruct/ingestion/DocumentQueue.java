package com.docstruct.ingestion;

import com.docstruct.common.DocStructProperties;
import java.util.UUID;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Puts uploaded document ids on Kafka. The message is just the id: the file and its details are
 * already saved, so the worker loads everything it needs from the database. The id is also the
 * message key, so all messages for one document go to the same partition, in order.
 */
@Component
public class DocumentQueue {

    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    public DocumentQueue(KafkaTemplate<String, String> kafka, DocStructProperties properties) {
        this.kafka = kafka;
        this.topic = properties.messaging().uploadedTopic();
    }

    public void enqueue(UUID documentId) {
        kafka.send(topic, documentId.toString(), documentId.toString());
    }

    /** Creates the topic on startup if it does not exist yet (Spring's KafkaAdmin does this for NewTopic beans). */
    @Configuration(proxyBeanMethods = false)
    static class TopicConfig {

        @Bean
        NewTopic documentsUploadedTopic(DocStructProperties properties) {
            return TopicBuilder.name(properties.messaging().uploadedTopic()).partitions(3).replicas(1).build();
        }
    }
}
