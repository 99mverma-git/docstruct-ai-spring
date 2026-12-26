package com.docstruct.extraction;

/** What a piece of extracted layout is, as reported by the extractor. */
public enum BlockRole {
    TITLE,
    SECTION_HEADING,
    PARAGRAPH,
    LIST_ITEM,
    TABLE,
    FOOTNOTE,
    PAGE_HEADER,
    PAGE_FOOTER,
    PAGE_NUMBER;

    /** Page furniture repeats on every page and is not part of the document's content. */
    public boolean isPageFurniture() {
        return this == PAGE_HEADER || this == PAGE_FOOTER || this == PAGE_NUMBER;
    }
}
