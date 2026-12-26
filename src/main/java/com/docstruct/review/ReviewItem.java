package com.docstruct.review;

import com.docstruct.export.ComponentView;
import java.util.UUID;

/** A component waiting for review, with enough context to judge it. */
public record ReviewItem(UUID documentId, String documentTitle, String sectionHeading, ComponentView component) {
}
