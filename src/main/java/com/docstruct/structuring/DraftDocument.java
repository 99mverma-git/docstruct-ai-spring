package com.docstruct.structuring;

import java.util.List;

/**
 * The structured document produced by plain Java rules, before any AI.
 *
 * @param title      title found in the document, or null
 * @param sections   sections in reading order
 * @param pageCount  number of pages
 * @param sourceText all content text of the source (page headers/footers removed), used to check no text was lost
 */
public record DraftDocument(String title, List<DraftSection> sections, int pageCount, String sourceText) {

    /** All components in reading order, across sections. */
    public List<DraftComponent> allComponents() {
        return sections.stream().flatMap(section -> section.components().stream()).toList();
    }
}
