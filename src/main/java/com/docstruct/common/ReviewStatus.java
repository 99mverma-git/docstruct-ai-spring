package com.docstruct.common;

/** Review state of a single component. */
public enum ReviewStatus {
    /** Confidence was above the threshold, accepted without review. */
    AUTO_ACCEPTED,
    /** Confidence was below the threshold, waiting for a reviewer. */
    NEEDS_REVIEW,
    /** A reviewer confirmed it as it was. */
    APPROVED,
    /** A reviewer changed its type, content or tags. */
    CORRECTED
}
