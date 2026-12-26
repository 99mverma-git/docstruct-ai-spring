package com.docstruct.common;

/** Lifecycle of an uploaded document. */
public enum DocumentStatus {
    /** Uploaded and queued on Kafka, not picked up yet. */
    PENDING,
    /** A worker is extracting and structuring it. */
    PROCESSING,
    /** Processed; some components need a human to check them. */
    NEEDS_REVIEW,
    /** Processed and every component is accepted or reviewed. */
    COMPLETED,
    /** Processing failed; see the error message. */
    FAILED
}
