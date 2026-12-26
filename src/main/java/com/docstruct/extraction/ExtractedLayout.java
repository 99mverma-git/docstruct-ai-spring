package com.docstruct.extraction;

import java.util.List;

/**
 * Everything an extractor read from a document.
 *
 * @param blocks    layout blocks in reading order
 * @param pageCount number of pages (1 for formats without pages, such as DOCX)
 * @param extractor name of the extractor that produced it, e.g. "local-pdfbox" or "azure-document-intelligence"
 */
public record ExtractedLayout(List<LayoutBlock> blocks, int pageCount, String extractor) {
}
