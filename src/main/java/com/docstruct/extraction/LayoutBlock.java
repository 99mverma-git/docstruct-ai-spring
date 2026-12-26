package com.docstruct.extraction;

import java.util.List;

/**
 * One block of extracted layout in reading order.
 *
 * @param role      what the block is (heading, paragraph, table ...)
 * @param text      the block's text; for tables, the cells joined row by row
 * @param page      1-based page number
 * @param level     heading level (1 = top level) when the extractor knows it, otherwise 0
 * @param tableRows table cells row by row; null when the block is not a table
 */
public record LayoutBlock(BlockRole role, String text, int page, int level, List<List<String>> tableRows) {

    public static LayoutBlock of(BlockRole role, String text, int page) {
        return new LayoutBlock(role, text, page, 0, null);
    }

    public static LayoutBlock heading(String text, int page, int level) {
        return new LayoutBlock(BlockRole.SECTION_HEADING, text, page, level, null);
    }

    public static LayoutBlock table(List<List<String>> rows, int page) {
        String text = String.join("\n", rows.stream().map(row -> String.join(" | ", row)).toList());
        return new LayoutBlock(BlockRole.TABLE, text, page, 0, rows);
    }
}
