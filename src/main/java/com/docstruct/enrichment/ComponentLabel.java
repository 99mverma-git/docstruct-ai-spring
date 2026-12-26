package com.docstruct.enrichment;

import com.docstruct.common.ComponentType;
import java.util.List;

/**
 * What enrichment decided about one component.
 *
 * @param index      position of the component in {@code DraftDocument.allComponents()}
 * @param type       refined component type
 * @param tags       metadata tags such as "topic:kyc" or "regulation:SEBI/HO/..."
 * @param confidence 0.0 to 1.0; below the review threshold the component goes to human review
 */
public record ComponentLabel(int index, ComponentType type, List<String> tags, double confidence) {
}
