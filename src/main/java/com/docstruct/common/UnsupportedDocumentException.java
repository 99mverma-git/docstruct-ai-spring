package com.docstruct.common;

/** Thrown when an uploaded file is empty or not a supported type. Mapped to HTTP 400. */
public class UnsupportedDocumentException extends RuntimeException {

    public UnsupportedDocumentException(String message) {
        super(message);
    }
}
