package com.docstruct.storage;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** JPA converters that store small Java lists as JSON text columns. */
public final class JsonColumnConverters {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private JsonColumnConverters() {
    }

    /** Component tags, e.g. ["topic:kyc","amount:₹10,000"]. */
    @Converter
    public static class TagsConverter implements AttributeConverter<List<String>, String> {

        @Override
        public String convertToDatabaseColumn(List<String> tags) {
            return tags == null ? "[]" : MAPPER.writeValueAsString(tags);
        }

        @Override
        public List<String> convertToEntityAttribute(String json) {
            return json == null || json.isBlank() ? List.of() : MAPPER.readValue(json, new TypeReference<List<String>>() {
            });
        }
    }

    /** Table rows, each row a list of cell texts. Null for components that are not tables. */
    @Converter
    public static class TableRowsConverter implements AttributeConverter<List<List<String>>, String> {

        @Override
        public String convertToDatabaseColumn(List<List<String>> rows) {
            return rows == null || rows.isEmpty() ? null : MAPPER.writeValueAsString(rows);
        }

        @Override
        public List<List<String>> convertToEntityAttribute(String json) {
            return json == null || json.isBlank() ? null : MAPPER.readValue(json, new TypeReference<List<List<String>>>() {
            });
        }
    }
}
