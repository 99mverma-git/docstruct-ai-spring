package com.docstruct.extraction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Reads the two sample documents in src/test/resources/samples with the local extractor. */
class LocalDocumentExtractorTest {

    private final LocalDocumentExtractor extractor = new LocalDocumentExtractor();

    @Test
    void readsWordStructureFromStyles() throws Exception {
        ExtractedLayout layout = extractor.extract(sample("sample-regulatory-circular.docx"), "sample-regulatory-circular.docx");

        assertThat(layout.extractor()).isEqualTo("local-poi");
        assertThat(blocks(layout, BlockRole.TITLE)).singleElement()
                .extracting(LayoutBlock::text).isEqualTo("Master Direction on Customer Due Diligence (Sample)");
        assertThat(blocks(layout, BlockRole.SECTION_HEADING)).extracting(LayoutBlock::text)
                .contains("1. Introduction", "2. Definitions", "3. Requirements", "3.1 Penalties");
        assertThat(blocks(layout, BlockRole.SECTION_HEADING)).filteredOn(b -> b.text().equals("3.1 Penalties"))
                .singleElement().extracting(LayoutBlock::level).isEqualTo(2);
        assertThat(blocks(layout, BlockRole.LIST_ITEM)).hasSize(3);

        LayoutBlock table = blocks(layout, BlockRole.TABLE).getFirst();
        assertThat(table.tableRows()).hasSize(4);
        assertThat(table.tableRows().getFirst()).containsExactly("Customer category", "Risk level", "Review period");
    }

    @Test
    void rebuildsPdfStructureFromFontSizesAndSpacing() throws Exception {
        ExtractedLayout layout = extractor.extract(sample("sample-fund-factsheet.pdf"), "sample-fund-factsheet.pdf");

        assertThat(layout.extractor()).isEqualTo("local-pdfbox");
        assertThat(layout.pageCount()).isEqualTo(2);
        assertThat(blocks(layout, BlockRole.TITLE)).singleElement()
                .extracting(LayoutBlock::text).isEqualTo("Acme Equity Growth Fund (Sample)");
        assertThat(blocks(layout, BlockRole.SECTION_HEADING)).extracting(LayoutBlock::text)
                .contains("Fund Overview", "Investment Objective", "Key Facts", "Portfolio Highlights", "Risk Factors", "Disclaimer");
        assertThat(blocks(layout, BlockRole.LIST_ITEM)).hasSize(4);
        // The repeated header line and the page numbers are recognised as page furniture.
        assertThat(layout.blocks()).filteredOn(b -> b.role().isPageFurniture()).hasSizeGreaterThanOrEqualTo(4);
        assertThat(blocks(layout, BlockRole.PARAGRAPH)).noneMatch(b -> b.text().startsWith("Acme Mutual Fund (Sample) | Monthly"));
    }

    @Test
    void rejectsUnsupportedFiles() {
        assertThatThrownBy(() -> extractor.extract(Path.of("notes.txt"), "notes.txt"))
                .isInstanceOf(ExtractionException.class)
                .hasMessageContaining("PDF or DOCX");
    }

    private static List<LayoutBlock> blocks(ExtractedLayout layout, BlockRole role) {
        return layout.blocks().stream().filter(block -> block.role() == role).toList();
    }

    static Path sample(String name) throws URISyntaxException {
        return Path.of(LocalDocumentExtractorTest.class.getResource("/samples/" + name).toURI());
    }
}
