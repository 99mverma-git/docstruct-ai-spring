package com.docstruct.validation;

import java.util.List;

/**
 * Result of validating one structured document.
 *
 * @param schemaErrors problems found by the JSON Schema check; empty when valid
 * @param textCoverage share of the source text (0.0 to 1.0) that ended up in the structured output
 */
public record ValidationReport(List<String> schemaErrors, double textCoverage) {

    public boolean schemaValid() {
        return schemaErrors.isEmpty();
    }
}
