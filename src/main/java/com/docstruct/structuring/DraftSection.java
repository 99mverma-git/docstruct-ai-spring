package com.docstruct.structuring;

import java.util.List;

/**
 * A section before enrichment.
 *
 * @param level      1 = top-level heading, 2 = sub-heading ...; 0 = content before the first heading
 * @param heading    heading text, or null for level 0
 * @param components components in reading order
 */
public record DraftSection(int level, String heading, List<DraftComponent> components) {
}
