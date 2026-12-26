package com.docstruct.structuring;

import com.docstruct.common.ComponentType;
import java.util.List;

/**
 * A component before enrichment.
 *
 * @param type      layout type: PARAGRAPH, LIST, TABLE or NOTE (enrichment may refine it)
 * @param content   the component's text; list items are joined with new lines
 * @param page      1-based source page
 * @param tableRows table cells row by row, or null
 */
public record DraftComponent(ComponentType type, String content, int page, List<List<String>> tableRows) {
}
