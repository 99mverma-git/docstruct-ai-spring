package com.docstruct;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for DocStruct AI.
 *
 * <p>{@code @SpringBootApplication} scans {@code com.docstruct} and all its sub-packages for
 * Spring components, and auto-configures the web server and Actuator from the dependencies in
 * {@code pom.xml}.
 */
@SpringBootApplication
public class DocStructApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocStructApplication.class, args);
    }
}
