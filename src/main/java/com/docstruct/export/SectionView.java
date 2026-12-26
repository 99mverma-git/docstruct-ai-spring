package com.docstruct.export;

import java.util.List;
import java.util.UUID;

/** A section in the structured output. Level 0 holds content before the first heading. */
public record SectionView(UUID id, int level, String heading, List<ComponentView> components) {
}
