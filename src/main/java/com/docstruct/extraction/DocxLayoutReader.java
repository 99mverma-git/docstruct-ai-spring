package com.docstruct.extraction;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFStyle;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

/**
 * Reads Word (.docx) files with Apache POI. Word stores real structure (Title and Heading N
 * styles, numbered lists, tables), so no guessing is needed. DOCX has no fixed pages, so every
 * block is reported on page 1.
 */
class DocxLayoutReader {

    private static final Pattern HEADING_STYLE = Pattern.compile("heading\\s*(\\d)");

    ExtractedLayout read(Path file) {
        try (InputStream in = Files.newInputStream(file); XWPFDocument document = new XWPFDocument(in)) {
            List<LayoutBlock> blocks = new ArrayList<>();
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    readParagraph(document, paragraph, blocks);
                } else if (element instanceof XWPFTable table) {
                    readTable(table, blocks);
                }
            }
            return new ExtractedLayout(blocks, 1, "local-poi");
        } catch (IOException | RuntimeException e) {
            throw new ExtractionException("Could not read the Word document: " + e.getMessage(), e);
        }
    }

    private void readParagraph(XWPFDocument document, XWPFParagraph paragraph, List<LayoutBlock> blocks) {
        String text = paragraph.getText() == null ? "" : paragraph.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        String style = styleName(document, paragraph);
        if (style.equals("title")) {
            blocks.add(LayoutBlock.of(BlockRole.TITLE, text, 1));
            return;
        }
        Matcher heading = HEADING_STYLE.matcher(style);
        if (heading.find()) {
            blocks.add(LayoutBlock.heading(text, 1, Integer.parseInt(heading.group(1))));
            return;
        }
        if (paragraph.getNumID() != null || style.contains("list")) {
            blocks.add(LayoutBlock.of(BlockRole.LIST_ITEM, text, 1));
            return;
        }
        if (style.contains("footnote")) {
            blocks.add(LayoutBlock.of(BlockRole.FOOTNOTE, text, 1));
            return;
        }
        blocks.add(LayoutBlock.of(BlockRole.PARAGRAPH, text, 1));
    }

    private void readTable(XWPFTable table, List<LayoutBlock> blocks) {
        List<List<String>> rows = new ArrayList<>();
        for (XWPFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                cells.add(cell.getText() == null ? "" : cell.getText().trim());
            }
            if (cells.stream().anyMatch(cell -> !cell.isEmpty())) {
                rows.add(cells);
            }
        }
        if (!rows.isEmpty()) {
            blocks.add(LayoutBlock.table(rows, 1));
        }
    }

    /** The paragraph's style name in lower case ("title", "heading 1" ...), or "" when it has none. */
    private String styleName(XWPFDocument document, XWPFParagraph paragraph) {
        String styleId = paragraph.getStyle();
        if (styleId == null) {
            return "";
        }
        XWPFStyle style = document.getStyles() == null ? null : document.getStyles().getStyle(styleId);
        String name = style != null && style.getName() != null ? style.getName() : styleId;
        return name.toLowerCase(Locale.ROOT);
    }
}
