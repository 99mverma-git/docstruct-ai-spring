package com.docstruct.structuring;

import static org.assertj.core.api.Assertions.assertThat;

import com.docstruct.common.ComponentType;
import com.docstruct.extraction.BlockRole;
import com.docstruct.extraction.ExtractedLayout;
import com.docstruct.extraction.LayoutBlock;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Plain unit tests: no Spring, no files, just layout blocks in and a section tree out. */
class StructureBuilderTest {

    private final StructureBuilder builder = new StructureBuilder();

    @Test
    void buildsSectionsAndComponentsInReadingOrder() {
        ExtractedLayout layout = new ExtractedLayout(List.of(
                LayoutBlock.of(BlockRole.PAGE_HEADER, "Bank X | Confidential", 1),
                LayoutBlock.of(BlockRole.TITLE, "Lending Policy", 1),
                LayoutBlock.of(BlockRole.PARAGRAPH, "Intro before any heading.", 1),
                LayoutBlock.heading("1. Scope", 1, 0),
                LayoutBlock.of(BlockRole.PARAGRAPH, "Applies to all retail loans.", 1),
                LayoutBlock.of(BlockRole.LIST_ITEM, "Home loans", 1),
                LayoutBlock.of(BlockRole.LIST_ITEM, "Car loans", 1),
                LayoutBlock.heading("1.2 Exclusions", 2, 0),
                LayoutBlock.table(List.of(List.of("Product", "Reason"), List.of("Gold loans", "Separate policy")), 2),
                LayoutBlock.of(BlockRole.FOOTNOTE, "See annex A.", 2),
                LayoutBlock.of(BlockRole.PAGE_NUMBER, "2", 2)),
                2, "test");

        DraftDocument document = builder.build(layout);

        assertThat(document.title()).isEqualTo("Lending Policy");
        assertThat(document.sections()).extracting(DraftSection::heading).containsExactly(null, "1. Scope", "1.2 Exclusions");
        assertThat(document.sections()).extracting(DraftSection::level).containsExactly(0, 1, 2);

        DraftSection scope = document.sections().get(1);
        assertThat(scope.components()).extracting(DraftComponent::type).containsExactly(ComponentType.PARAGRAPH, ComponentType.LIST);
        assertThat(scope.components().get(1).content()).isEqualTo("Home loans\nCar loans");

        DraftSection exclusions = document.sections().get(2);
        assertThat(exclusions.components()).extracting(DraftComponent::type).containsExactly(ComponentType.TABLE, ComponentType.NOTE);
        assertThat(exclusions.components().getFirst().tableRows()).hasSize(2);

        assertThat(document.sourceText()).doesNotContain("Confidential").doesNotContain("\n2\n");
    }

    @Test
    void usesFirstHeadingAsTitleWhenThereIsNoTitle() {
        ExtractedLayout layout = new ExtractedLayout(List.of(
                LayoutBlock.heading("Annual Report 2025", 1, 1),
                LayoutBlock.of(BlockRole.PARAGRAPH, "Revenue grew.", 1)), 1, "test");

        assertThat(builder.build(layout).title()).isEqualTo("Annual Report 2025");
    }
}
