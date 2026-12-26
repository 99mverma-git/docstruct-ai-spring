package com.docstruct.extraction;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Free, offline extractor: PDFBox for PDF and Apache POI for Word. Needs no API keys, so the
 * whole application works out of the box. This is the default.
 */
public class LocalDocumentExtractor implements DocumentExtractor {

    private final PdfLayoutReader pdfReader = new PdfLayoutReader();
    private final DocxLayoutReader docxReader = new DocxLayoutReader();

    @Override
    public ExtractedLayout extract(Path file, String filename) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf")) {
            return pdfReader.read(file);
        }
        if (name.endsWith(".docx")) {
            return docxReader.read(file);
        }
        throw new ExtractionException("Unsupported file type: " + filename + ". Upload a PDF or DOCX file.");
    }

    @Override
    public String name() {
        return "local (PDFBox + Apache POI)";
    }
}
