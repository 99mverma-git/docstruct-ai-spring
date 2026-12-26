package com.docstruct;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the full Spring application context and checks that the app reports itself healthy.
 * If any configuration or bean is broken, this test fails.
 */
@SpringBootTest
class DocStructApplicationTests {

    @Autowired
    HealthEndpoint healthEndpoint;

    @Test
    void applicationStartsAndIsHealthy() {
        assertThat(healthEndpoint.health().getStatus()).isEqualTo(Status.UP);
    }
}
