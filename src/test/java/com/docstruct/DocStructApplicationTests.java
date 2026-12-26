package com.docstruct;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.apache.kafka.clients.admin.AdminClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaAdmin;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Starts the whole application against real PostgreSQL (with pgvector) and Kafka running in
 * Docker. {@code @ServiceConnection} points Spring Boot at the containers automatically, so no
 * URLs or passwords are needed here.
 */
@SpringBootTest
@Testcontainers
class DocStructApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("pgvector/pgvector:pg17");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.0");

    @Autowired
    HealthEndpoint healthEndpoint;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    KafkaAdmin kafkaAdmin;

    @Test
    void applicationIsHealthyWithDatabaseConnected() {
        assertThat(healthEndpoint.health().getStatus()).isEqualTo(Status.UP);
        assertThat(healthEndpoint.healthForPath("db").getStatus()).isEqualTo(Status.UP);
    }

    @Test
    void flywayEnablesPgvectorExtension() {
        Integer vectorExtensions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_extension WHERE extname = 'vector'", Integer.class);

        assertThat(vectorExtensions).isEqualTo(1);
    }

    @Test
    void applicationCanReachKafka() throws Exception {
        Map<String, Object> config = kafkaAdmin.getConfigurationProperties();
        try (AdminClient admin = AdminClient.create(config)) {
            String clusterId = admin.describeCluster().clusterId().get();
            assertThat(clusterId).isNotBlank();
        }
    }
}
