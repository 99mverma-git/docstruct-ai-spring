package com.docstruct.validation;

import com.docstruct.export.StructuredDocumentView;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks a structured document against our schema, {@code schemas/structured-document.v1.json}.
 *
 * <p>The schema is the contract for the output: required fields, allowed component types,
 * confidence between 0 and 1, tables must have rows, and so on. If the code (or an LLM answer)
 * ever produces something outside the contract, it is caught here instead of reaching users.
 *
 * <p>Note on Jackson: Spring Boot 4 uses Jackson 3 ({@code tools.jackson}); the schema library
 * still uses Jackson 2 ({@code com.fasterxml}). We write JSON with Jackson 3 and read it back into
 * a Jackson 2 tree for the validator.
 */
@Component
public class SchemaValidator {

    private static final String SCHEMA_PATH = "schemas/structured-document.v1.json";
    private static final int MAX_ERRORS = 20;

    private final JsonSchema schema;
    private final JsonMapper jsonMapper;
    private final ObjectMapper jackson2 = new ObjectMapper();

    public SchemaValidator(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
        try (InputStream in = new ClassPathResource(SCHEMA_PATH).getInputStream()) {
            this.schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012).getSchema(in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load " + SCHEMA_PATH, e);
        }
    }

    public List<String> validate(StructuredDocumentView document) {
        try {
            JsonNode json = jackson2.readTree(jsonMapper.writeValueAsString(document));
            Set<ValidationMessage> messages = schema.validate(json);
            return messages.stream().map(ValidationMessage::getMessage).sorted().limit(MAX_ERRORS).toList();
        } catch (IOException e) {
            return List.of("Could not serialise document for validation: " + e.getMessage());
        }
    }
}
