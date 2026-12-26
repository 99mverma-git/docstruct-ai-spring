package com.docstruct.structuring;

import com.docstruct.common.ComponentType;
import com.docstruct.extraction.BlockRole;
import com.docstruct.extraction.ExtractedLayout;
import com.docstruct.extraction.LayoutBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Builds the section and component tree from extracted layout, using plain rules and no AI.
 * This step is fast, free and predictable, so AI is only used afterwards, for the parts that
 * need judgement.
 *
 * <p>Rules:
 * <ol>
 *   <li>Page headers, footers and page numbers are dropped.</li>
 *   <li>The first title becomes the document title.</li>
 *   <li>Each heading starts a new section. Its level comes from the extractor, or else from its
 *       numbering ("2.1.3" is level 3), or else 1.</li>
 *   <li>Content before the first heading goes into a level-0 section with no heading.</li>
 *   <li>Consecutive list items are merged into one LIST component.</li>
 *   <li>Tables become TABLE components, footnotes become NOTE components, everything else is a
 *       PARAGRAPH.</li>
 * </ol>
 */
@Component
public class StructureBuilder {

    private static final Pattern NUMBERING = Pattern.compile("^(\\d+(\\.\\d+)*)\\.?\\s+.*");

    public DraftDocument build(ExtractedLayout layout) {
        String title = null;
        List<DraftSection> sections = new ArrayList<>();
        SectionBuilder current = new SectionBuilder(0, null);
        List<String> listItems = new ArrayList<>();
        int listPage = 1;
        StringBuilder sourceText = new StringBuilder();

        for (LayoutBlock block : layout.blocks()) {
            if (block.role().isPageFurniture() || block.text() == null || block.text().isBlank()) {
                continue;
            }
            sourceText.append(block.text()).append('\n');

            if (block.role() != BlockRole.LIST_ITEM && !listItems.isEmpty()) {
                current.add(listComponent(listItems, listPage));
                listItems.clear();
            }

            switch (block.role()) {
                case TITLE -> {
                    if (title == null) {
                        title = block.text().trim();
                    } else {
                        current.add(new DraftComponent(ComponentType.PARAGRAPH, block.text().trim(), block.page(), null));
                    }
                }
                case SECTION_HEADING -> {
                    if (current.hasContent() || current.heading != null) {
                        sections.add(current.build());
                    }
                    current = new SectionBuilder(headingLevel(block), block.text().trim());
                }
                case LIST_ITEM -> {
                    if (listItems.isEmpty()) {
                        listPage = block.page();
                    }
                    listItems.add(block.text().trim());
                }
                case TABLE -> current.add(new DraftComponent(ComponentType.TABLE, block.text().trim(), block.page(), block.tableRows()));
                case FOOTNOTE -> current.add(new DraftComponent(ComponentType.NOTE, block.text().trim(), block.page(), null));
                default -> current.add(new DraftComponent(ComponentType.PARAGRAPH, block.text().trim(), block.page(), null));
            }
        }
        if (!listItems.isEmpty()) {
            current.add(listComponent(listItems, listPage));
        }
        if (current.hasContent() || current.heading != null) {
            sections.add(current.build());
        }
        if (title == null) {
            title = sections.stream().map(DraftSection::heading).filter(heading -> heading != null).findFirst().orElse(null);
        }
        return new DraftDocument(title, sections, layout.pageCount(), sourceText.toString());
    }

    private DraftComponent listComponent(List<String> items, int page) {
        return new DraftComponent(ComponentType.LIST, String.join("\n", items), page, null);
    }

    private int headingLevel(LayoutBlock block) {
        if (block.level() > 0) {
            return block.level();
        }
        Matcher numbering = NUMBERING.matcher(block.text().trim());
        if (numbering.matches()) {
            return numbering.group(1).split("\\.").length;
        }
        return 1;
    }

    private static final class SectionBuilder {
        private final int level;
        private final String heading;
        private final List<DraftComponent> components = new ArrayList<>();

        SectionBuilder(int level, String heading) {
            this.level = level;
            this.heading = heading;
        }

        void add(DraftComponent component) {
            components.add(component);
        }

        boolean hasContent() {
            return !components.isEmpty();
        }

        DraftSection build() {
            return new DraftSection(level, heading, List.copyOf(components));
        }
    }
}
