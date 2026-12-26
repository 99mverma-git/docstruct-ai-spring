-- pg_trgm gives text similarity search, used to find similar components when no embedding model is configured.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- One row per uploaded file and its processing result.
CREATE TABLE documents (
    id                UUID PRIMARY KEY,
    original_filename TEXT         NOT NULL,
    content_type      TEXT,
    size_bytes        BIGINT       NOT NULL,
    storage_path      TEXT         NOT NULL,
    status            VARCHAR(30)  NOT NULL,
    document_type     VARCHAR(40),
    title             TEXT,
    issuer            TEXT,
    document_date     TEXT,
    summary           TEXT,
    page_count        INTEGER,
    text_coverage     DOUBLE PRECISION,
    extractor         VARCHAR(40),
    enrichment_mode   VARCHAR(40),
    error_message     TEXT,
    warnings          TEXT,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_documents_created_at ON documents (created_at DESC);

-- Sections in reading order. level 0 is the content before the first heading.
CREATE TABLE sections (
    id          UUID PRIMARY KEY,
    document_id UUID    NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    position    INTEGER NOT NULL,
    level       INTEGER NOT NULL,
    heading     TEXT
);

CREATE INDEX idx_sections_document ON sections (document_id, position);

-- Typed components (paragraph, table, list, disclaimer ...) inside a section.
CREATE TABLE components (
    id            UUID PRIMARY KEY,
    document_id   UUID             NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    section_id    UUID             NOT NULL REFERENCES sections (id) ON DELETE CASCADE,
    position      INTEGER          NOT NULL,
    type          VARCHAR(30)      NOT NULL,
    content       TEXT             NOT NULL,
    table_json    TEXT,
    page_number   INTEGER,
    confidence    DOUBLE PRECISION NOT NULL,
    tags          TEXT,
    review_status VARCHAR(20)      NOT NULL,
    content_hash  VARCHAR(64)      NOT NULL,
    embedding     vector,
    created_at    TIMESTAMPTZ      NOT NULL,
    updated_at    TIMESTAMPTZ      NOT NULL
);

CREATE INDEX idx_components_section ON components (section_id, position);
CREATE INDEX idx_components_review ON components (review_status);
CREATE INDEX idx_components_hash ON components (content_hash);
CREATE INDEX idx_components_content_trgm ON components USING gin (content gin_trgm_ops);

-- Who did what, and when: uploads, processing results, approvals and corrections.
CREATE TABLE audit_events (
    id           UUID PRIMARY KEY,
    document_id  UUID         NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    component_id UUID,
    action       VARCHAR(40)  NOT NULL,
    actor        VARCHAR(100) NOT NULL,
    details      TEXT,
    created_at   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_audit_document ON audit_events (document_id, created_at);
