package com.docstruct.export;

import com.docstruct.common.ComponentType;
import com.docstruct.common.ReviewStatus;
import java.util.List;
import java.util.UUID;

/** A component in the structured output. {@code tableRows} is only set for tables. */
public record ComponentView(
        UUID id,
        ComponentType type,
        String content,
        List<List<String>> tableRows,
        Integer page,
        double confidence,
        List<String> tags,
        ReviewStatus reviewStatus) {
}
