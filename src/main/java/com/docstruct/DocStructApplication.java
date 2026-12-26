package com.docstruct;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for DocStruct AI.
 *
 * <p>{@code @SpringBootApplication} scans {@code com.docstruct} and all its sub-packages for
 * Spring components, and auto-configures the web server, database, Kafka and Actuator from the dependencies in
 * {@code pom.xml}. {@code @ConfigurationPropertiesScan} binds the {@code docstruct.*} settings
 * to {@link com.docstruct.common.DocStructProperties}.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DocStructApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocStructApplication.class, args);
    }
}
