package com.docstruct.extraction;

import java.nio.file.Path;

/**
 * Reads the layout of a document: headings, paragraphs, lists, tables and their pages.
 *
 * <p>This is the only place that knows how documents are read. The rest of the pipeline works on
 * {@link ExtractedLayout}, so the implementation can be swapped (local libraries or Azure AI
 * Document Intelligence) with one setting: {@code docstruct.extraction.provider}.
 */
public interface DocumentExtractor {

    ExtractedLayout extract(Path file, String filename);

    /** Short name shown in the UI and stored with each document. */
    String name();
}
