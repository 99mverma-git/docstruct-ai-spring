package com.docstruct.extraction;

import com.azure.ai.documentintelligence.DocumentIntelligenceClient;
import com.azure.ai.documentintelligence.models.AnalyzeDocumentOptions;
import com.azure.ai.documentintelligence.models.AnalyzeResult;
import com.azure.ai.documentintelligence.models.BoundingRegion;
import com.azure.ai.documentintelligence.models.DocumentParagraph;
import com.azure.ai.documentintelligence.models.DocumentSpan;
import com.azure.ai.documentintelligence.models.DocumentTable;
import com.azure.ai.documentintelligence.models.DocumentTableCell;
import com.azure.ai.documentintelligence.models.ParagraphRole;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Extractor backed by Azure AI Document Intelligence's {@code prebuilt-layout} model.
 *
 * <p>The layout model works on any document (PDF, scans, images, DOCX) and returns paragraphs
 * with roles (title, sectionHeading, pageHeader, footnote ...) in reading order, plus tables with
 * their cells. Paragraphs that sit inside a table are skipped, because the table already carries
 * that text.
 */
public class AzureDocumentExtractor implements DocumentExtractor {

    private final DocumentIntelligenceClient client;
    private final String modelId;

    public AzureDocumentExtractor(DocumentIntelligenceClient client, String modelId) {
        this.client = client;
        this.modelId = modelId;
    }

    @Override
    public ExtractedLayout extract(Path file, String filename) {
        AnalyzeResult result;
        try {
            byte[] bytes = Files.readAllBytes(file);
            result = client.beginAnalyzeDocument(modelId, new AnalyzeDocumentOptions(bytes)).getFinalResult();
        } catch (IOException | RuntimeException e) {
            throw new ExtractionException("Azure Document Intelligence could not analyse the file: " + e.getMessage(), e);
        }
        return toLayout(result);
    }

    @Override
    public String name() {
        return "azure-document-intelligence (" + modelId + ")";
    }

    private ExtractedLayout toLayout(AnalyzeResult result) {
        List<DocumentTable> tables = result.getTables() == null ? List.of() : result.getTables();
        List<Positioned> items = new ArrayList<>();

        if (result.getParagraphs() != null) {
            for (DocumentParagraph paragraph : result.getParagraphs()) {
                int offset = firstOffset(paragraph.getSpans());
                if (insideAnyTable(offset, tables)) {
                    continue;
                }
                items.add(new Positioned(offset, toBlock(paragraph)));
            }
        }
        for (DocumentTable table : tables) {
            items.add(new Positioned(firstOffset(table.getSpans()), LayoutBlock.table(rows(table), page(table.getBoundingRegions()))));
        }

        items.sort(Comparator.comparingInt(Positioned::offset));
        int pageCount = result.getPages() == null ? 1 : Math.max(1, result.getPages().size());
        return new ExtractedLayout(items.stream().map(Positioned::block).toList(), pageCount, "azure-document-intelligence");
    }

    private record Positioned(int offset, LayoutBlock block) {
    }

    private LayoutBlock toBlock(DocumentParagraph paragraph) {
        String text = paragraph.getContent() == null ? "" : paragraph.getContent().trim();
        int page = page(paragraph.getBoundingRegions());
        ParagraphRole role = paragraph.getRole();
        if (role == null) {
            return LayoutBlock.of(BlockRole.PARAGRAPH, text, page);
        }
        if (role.equals(ParagraphRole.TITLE)) {
            return LayoutBlock.of(BlockRole.TITLE, text, page);
        }
        if (role.equals(ParagraphRole.SECTION_HEADING)) {
            return LayoutBlock.heading(text, page, 0);
        }
        if (role.equals(ParagraphRole.PAGE_HEADER)) {
            return LayoutBlock.of(BlockRole.PAGE_HEADER, text, page);
        }
        if (role.equals(ParagraphRole.PAGE_FOOTER)) {
            return LayoutBlock.of(BlockRole.PAGE_FOOTER, text, page);
        }
        if (role.equals(ParagraphRole.PAGE_NUMBER)) {
            return LayoutBlock.of(BlockRole.PAGE_NUMBER, text, page);
        }
        if (role.equals(ParagraphRole.FOOTNOTE)) {
            return LayoutBlock.of(BlockRole.FOOTNOTE, text, page);
        }
        return LayoutBlock.of(BlockRole.PARAGRAPH, text, page);
    }

    private List<List<String>> rows(DocumentTable table) {
        String[][] grid = new String[table.getRowCount()][table.getColumnCount()];
        for (DocumentTableCell cell : table.getCells()) {
            if (cell.getRowIndex() < grid.length && cell.getColumnIndex() < grid[0].length) {
                grid[cell.getRowIndex()][cell.getColumnIndex()] = cell.getContent() == null ? "" : cell.getContent().trim();
            }
        }
        List<List<String>> rows = new ArrayList<>();
        for (String[] row : grid) {
            List<String> cells = new ArrayList<>();
            for (String cell : row) {
                cells.add(cell == null ? "" : cell);
            }
            rows.add(cells);
        }
        return rows;
    }

    private boolean insideAnyTable(int offset, List<DocumentTable> tables) {
        for (DocumentTable table : tables) {
            if (table.getSpans() == null) {
                continue;
            }
            for (DocumentSpan span : table.getSpans()) {
                if (offset >= span.getOffset() && offset < span.getOffset() + span.getLength()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int firstOffset(List<DocumentSpan> spans) {
        return spans == null || spans.isEmpty() ? Integer.MAX_VALUE : spans.get(0).getOffset();
    }

    private static int page(List<BoundingRegion> regions) {
        return regions == null || regions.isEmpty() ? 1 : regions.get(0).getPageNumber();
    }
}
