package com.docstruct.extraction;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Reads PDF files with Apache PDFBox.
 *
 * <p>A PDF only stores positioned text, not structure, so this reader rebuilds it from visual
 * clues, the same clues a person uses:
 * <ul>
 *   <li><b>Font size:</b> text clearly larger than the body text is a heading; the largest
 *       heading on page 1 is the title. Bigger headings get a higher level.</li>
 *   <li><b>Numbering and bold:</b> short lines such as "2.1 Eligibility" or a bold line on its
 *       own are headings too.</li>
 *   <li><b>Spacing:</b> a vertical gap larger than normal line spacing starts a new paragraph.</li>
 *   <li><b>Repetition:</b> the same first or last line on most pages is a page header or footer;
 *       a line with only a number is a page number.</li>
 *   <li><b>Bullets:</b> lines starting with •, -, (a), 1) ... are list items.</li>
 * </ul>
 * Tables are not detected in PDFs by this reader; Azure AI Document Intelligence does that.
 */
class PdfLayoutReader {

    private static final Pattern NUMBERED_HEADING = Pattern.compile("^(\\d+(\\.\\d+)*)\\.?\\s+\\p{Lu}.*");
    private static final Pattern LIST_MARKER = Pattern.compile("^([•●▪◦\\-–*]|\\(?[a-z0-9ivx]{1,4}[).])\\s+.*");
    private static final Pattern PAGE_NUMBER = Pattern.compile("^(page\\s+)?\\d+(\\s*(of|/)\\s*\\d+)?$", Pattern.CASE_INSENSITIVE);
    private static final double HEADING_SIZE_RATIO = 1.15;
    private static final double PARAGRAPH_GAP_RATIO = 1.8;
    private static final int MAX_HEADING_LENGTH = 120;

    ExtractedLayout read(Path file) {
        try (PDDocument document = Loader.loadPDF(file.toFile())) {
            WordCollector collector = new WordCollector();
            collector.setSortByPosition(true);
            collector.getText(document);
            List<Line> lines = groupIntoLines(collector.words);
            int pageCount = document.getNumberOfPages();
            return new ExtractedLayout(toBlocks(lines, pageCount), pageCount, "local-pdfbox");
        } catch (IOException | RuntimeException e) {
            throw new ExtractionException("Could not read the PDF: " + e.getMessage(), e);
        }
    }

    // ---- Step 1: collect words with their position and font ----

    private record Word(String text, int page, float y, float fontSize, boolean bold) {
    }

    /** PDFBox calls writeString once per word; we keep each word with its page, position and font. */
    private static final class WordCollector extends PDFTextStripper {

        private final List<Word> words = new ArrayList<>();

        @Override
        protected void writeString(String text, List<TextPosition> positions) {
            if (text == null || text.isBlank() || positions.isEmpty()) {
                return;
            }
            float size = 0;
            boolean bold = false;
            for (TextPosition position : positions) {
                size += position.getFontSizeInPt();
                String font = position.getFont() == null ? "" : String.valueOf(position.getFont().getName());
                bold |= font.toLowerCase(Locale.ROOT).contains("bold");
            }
            words.add(new Word(text.trim(), getCurrentPageNo(), positions.get(0).getYDirAdj(), size / positions.size(), bold));
        }
    }

    // ---- Step 2: group words into lines ----

    private record Line(String text, int page, float y, float fontSize, boolean bold) {
    }

    private List<Line> groupIntoLines(List<Word> words) {
        List<Line> lines = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        Word first = null;
        float sizeSum = 0;
        int count = 0;
        boolean allBold = true;
        for (Word word : words) {
            boolean sameLine = first != null && word.page() == first.page()
                    && Math.abs(word.y() - first.y()) < Math.max(2f, first.fontSize() * 0.5f);
            if (!sameLine && first != null) {
                lines.add(new Line(text.toString().trim(), first.page(), first.y(), sizeSum / count, allBold));
                text.setLength(0);
                sizeSum = 0;
                count = 0;
                allBold = true;
            }
            if (!sameLine) {
                first = word;
            }
            text.append(word.text()).append(' ');
            sizeSum += word.fontSize();
            count++;
            allBold &= word.bold();
        }
        if (first != null) {
            lines.add(new Line(text.toString().trim(), first.page(), first.y(), sizeSum / count, allBold));
        }
        return lines;
    }

    // ---- Step 3: turn lines into layout blocks ----

    private List<LayoutBlock> toBlocks(List<Line> lines, int pageCount) {
        if (lines.isEmpty()) {
            return List.of();
        }
        float bodySize = bodyFontSize(lines);
        Set<String> furniture = repeatedHeadersAndFooters(lines, pageCount);
        Map<Float, Integer> headingLevels = headingLevelsBySize(lines, bodySize);
        float titleSize = titleFontSize(lines, bodySize);

        List<LayoutBlock> blocks = new ArrayList<>();
        StringBuilder paragraph = new StringBuilder();
        BlockRole paragraphRole = BlockRole.PARAGRAPH;
        int paragraphPage = 1;
        Line previous = null;
        boolean titleDone = false;

        for (Line line : lines) {
            String text = line.text();
            boolean isFurniture = furniture.contains(furnitureKey(text));
            boolean isPageNumber = PAGE_NUMBER.matcher(text).matches();
            boolean isHeading = !isFurniture && !isPageNumber && isHeading(line, bodySize);
            boolean startsListItem = LIST_MARKER.matcher(text).matches();
            boolean bigGap = previous == null || previous.page() != line.page()
                    || (line.y() - previous.y()) > previous.fontSize() * PARAGRAPH_GAP_RATIO;

            if (isFurniture || isPageNumber || isHeading || startsListItem || bigGap) {
                flush(blocks, paragraph, paragraphRole, paragraphPage);
            }

            if (isFurniture || isPageNumber) {
                blocks.add(LayoutBlock.of(isPageNumber ? BlockRole.PAGE_NUMBER : BlockRole.PAGE_HEADER, text, line.page()));
                previous = line;
                continue;
            }
            if (isHeading) {
                if (!titleDone && line.page() == 1 && titleSize > 0 && line.fontSize() >= titleSize - 0.1f) {
                    blocks.add(LayoutBlock.of(BlockRole.TITLE, text, line.page()));
                    titleDone = true;
                } else {
                    blocks.add(LayoutBlock.heading(text, line.page(), headingLevel(line, headingLevels)));
                }
                previous = line;
                continue;
            }
            if (paragraph.isEmpty()) {
                paragraphRole = startsListItem ? BlockRole.LIST_ITEM : BlockRole.PARAGRAPH;
                paragraphPage = line.page();
            }
            paragraph.append(text).append(' ');
            previous = line;
        }
        flush(blocks, paragraph, paragraphRole, paragraphPage);
        return blocks;
    }

    private void flush(List<LayoutBlock> blocks, StringBuilder paragraph, BlockRole role, int page) {
        String text = paragraph.toString().trim();
        if (!text.isEmpty()) {
            blocks.add(LayoutBlock.of(role, text, page));
        }
        paragraph.setLength(0);
    }

    private boolean isHeading(Line line, float bodySize) {
        String text = line.text();
        if (text.length() > MAX_HEADING_LENGTH || text.endsWith(".") || text.endsWith(",")) {
            return false;
        }
        if (line.fontSize() >= bodySize * HEADING_SIZE_RATIO) {
            return true;
        }
        boolean shortLine = text.length() <= 80 && text.split("\\s+").length <= 12;
        return shortLine && (line.bold() || NUMBERED_HEADING.matcher(text).matches());
    }

    private int headingLevel(Line line, Map<Float, Integer> levelsBySize) {
        Integer bySize = levelsBySize.get(roundSize(line.fontSize()));
        if (bySize != null) {
            return bySize;
        }
        var numbered = NUMBERED_HEADING.matcher(line.text());
        if (numbered.matches()) {
            return numbered.group(1).split("\\.").length;
        }
        return levelsBySize.size() + 1;
    }

    /** The most common font size, weighted by text length: that is the body text. */
    private float bodyFontSize(List<Line> lines) {
        Map<Float, Integer> weight = new HashMap<>();
        for (Line line : lines) {
            weight.merge(roundSize(line.fontSize()), line.text().length(), Integer::sum);
        }
        return weight.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(10f);
    }

    /** Distinct heading font sizes, largest first, mapped to levels 1, 2, 3 ... */
    private Map<Float, Integer> headingLevelsBySize(List<Line> lines, float bodySize) {
        TreeSet<Float> sizes = new TreeSet<>();
        for (Line line : lines) {
            float size = roundSize(line.fontSize());
            if (size >= bodySize * HEADING_SIZE_RATIO) {
                sizes.add(size);
            }
        }
        float titleSize = titleFontSize(lines, bodySize);
        Map<Float, Integer> levels = new HashMap<>();
        int level = 1;
        for (Float size : sizes.descendingSet()) {
            if (size == titleSize && sizes.size() > 1) {
                continue;
            }
            levels.put(size, level++);
        }
        return levels;
    }

    /** The largest font size on page 1, if it is clearly bigger than the body text. */
    private float titleFontSize(List<Line> lines, float bodySize) {
        float max = 0;
        for (Line line : lines) {
            if (line.page() == 1) {
                max = Math.max(max, roundSize(line.fontSize()));
            }
        }
        return max >= bodySize * HEADING_SIZE_RATIO ? max : 0;
    }

    /** First and last lines that repeat on at least half the pages (ignoring digits) are headers or footers. */
    private Set<String> repeatedHeadersAndFooters(List<Line> lines, int pageCount) {
        if (pageCount < 2) {
            return Set.of();
        }
        Map<Integer, Line> firstOnPage = new HashMap<>();
        Map<Integer, Line> lastOnPage = new HashMap<>();
        for (Line line : lines) {
            firstOnPage.putIfAbsent(line.page(), line);
            lastOnPage.put(line.page(), line);
        }
        Map<String, Set<Integer>> pagesByKey = new HashMap<>();
        for (Map<Integer, Line> edge : List.of(firstOnPage, lastOnPage)) {
            for (Line line : edge.values()) {
                pagesByKey.computeIfAbsent(furnitureKey(line.text()), key -> new HashSet<>()).add(line.page());
            }
        }
        Set<String> repeated = new HashSet<>();
        int needed = Math.max(2, (int) Math.ceil(pageCount / 2.0));
        pagesByKey.forEach((key, pages) -> {
            if (!key.isBlank() && pages.size() >= needed) {
                repeated.add(key);
            }
        });
        return repeated;
    }

    private static String furnitureKey(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\d+", "#").replaceAll("\\s+", " ").trim();
    }

    private static float roundSize(float size) {
        return Math.round(size * 2) / 2f;
    }
}
