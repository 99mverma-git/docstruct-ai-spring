package com.docstruct.validation;

import com.docstruct.export.StructuredDocumentView;
import org.springframework.stereotype.Service;

/** Runs both checks on a structured document: the JSON Schema and the "no text lost" coverage. */
@Service
public class ValidationService {

    private final SchemaValidator schemaValidator;
    private final TextCoverageCalculator coverageCalculator;

    public ValidationService(SchemaValidator schemaValidator, TextCoverageCalculator coverageCalculator) {
        this.schemaValidator = schemaValidator;
        this.coverageCalculator = coverageCalculator;
    }

    public ValidationReport validate(StructuredDocumentView document, String sourceText) {
        return new ValidationReport(schemaValidator.validate(document), coverageCalculator.coverage(sourceText, document));
    }
}
