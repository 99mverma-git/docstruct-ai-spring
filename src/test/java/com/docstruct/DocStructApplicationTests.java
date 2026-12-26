package com.docstruct;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.apache.kafka.clients.admin.AdminClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaAdmin;

/** Starts the whole application against real PostgreSQL and Kafka and checks the infrastructure. */
@SpringBootTest(properties = "docstruct.storage.directory=target/test-uploads")
@Import(TestcontainersConfiguration.class)
class DocStructApplicationTests {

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
    void flywayCreatesSchemaAndExtensions() {
        Integer extensions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM pg_extension WHERE extname IN ('vector', 'pg_trgm')", Integer.class);
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_name IN ('documents','sections','components','audit_events')",
                Integer.class);

        assertThat(extensions).isEqualTo(2);
        assertThat(tables).isEqualTo(4);
    }

    @Test
    void applicationCanReachKafka() throws Exception {
        Map<String, Object> config = kafkaAdmin.getConfigurationProperties();
        try (AdminClient admin = AdminClient.create(config)) {
            assertThat(admin.describeCluster().clusterId().get()).isNotBlank();
        }
    }
}
