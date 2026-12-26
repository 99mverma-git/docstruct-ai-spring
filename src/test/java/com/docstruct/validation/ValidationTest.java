package com.docstruct.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.docstruct.common.ComponentType;
import com.docstruct.common.DocumentType;
import com.docstruct.common.ReviewStatus;
import com.docstruct.export.ComponentView;
import com.docstruct.export.SectionView;
import com.docstruct.export.StructuredDocumentView;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ValidationTest {

    private final SchemaValidator schemaValidator = new SchemaValidator(JsonMapper.builder().build());
    private final TextCoverageCalculator coverage = new TextCoverageCalculator();

    @Test
    void validDocumentPassesSchema() {
        assertThat(schemaValidator.validate(document(component(ComponentType.PARAGRAPH, "Hello world", null, 0.8)))).isEmpty();
    }

    @Test
    void schemaCatchesOutOfRangeConfidenceAndTableWithoutRows() {
        List<String> errors = schemaValidator.validate(document(
                component(ComponentType.PARAGRAPH, "Hello", null, 1.7),
                component(ComponentType.TABLE, "a | b", null, 0.9)));

        assertThat(errors).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void coverageMeasuresHowMuchSourceTextReachedTheOutput() {
        StructuredDocumentView output = document(component(ComponentType.PARAGRAPH, "Banks shall verify customers", null, 0.8));

        assertThat(coverage.coverage("Banks shall verify customers", output)).isEqualTo(1.0);
        assertThat(coverage.coverage("Banks shall verify customers every year", output)).isEqualTo(0.667);
    }

    private static ComponentView component(ComponentType type, String content, List<List<String>> rows, double confidence) {
        return new ComponentView(UUID.randomUUID(), type, content, rows, 1, confidence, List.of(), ReviewStatus.AUTO_ACCEPTED);
    }

    private static StructuredDocumentView document(ComponentView... components) {
        return new StructuredDocumentView(StructuredDocumentView.SCHEMA_VERSION, UUID.randomUUID(), "test.pdf", null,
                DocumentType.OTHER, "Test", null, null, null, 1, null, "test", "rules",
                List.of(new SectionView(UUID.randomUUID(), 1, "Heading", List.of(components))));
    }
}
