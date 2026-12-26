# DocStruct AI

[![CI](https://github.com/99mverma-git/docstruct-ai-spring/actions/workflows/ci.yml/badge.svg)](https://github.com/99mverma-git/docstruct-ai-spring/actions/workflows/ci.yml)

Turns **unstructured PDF and Word documents** into **structured, schema-driven components**, built with **Java 21, Spring Boot 4, Spring AI and React**.

Upload a document such as a regulatory circular, a mutual fund factsheet or an annual report. DocStruct AI reads its layout, rebuilds the section tree, classifies every component (paragraph, table, list, definition, requirement, risk statement, disclaimer), tags it with metadata, checks the result against a JSON Schema, sends doubtful parts to a human reviewer with a full audit trail, and exports everything as JSON or XML. Components can then be searched for reuse across documents.

**It runs with no API keys.** By default it uses free local libraries (PDFBox, Apache POI) and rule-based enrichment. Azure AI Document Intelligence and an LLM can be switched on with environment variables.

## How it works

```mermaid
flowchart TD
    UP[Upload API<br/>saves file, status PENDING] --> Q[Kafka topic<br/>docstruct.documents.uploaded]
    Q --> EX[1 · Extraction<br/>local PDFBox / POI or Azure Document Intelligence]
    EX --> ST[2 · Structuring<br/>plain Java rules build the section tree]
    ST --> EN[3 · Enrichment<br/>rules or Spring AI LLM: type, tags, metadata]
    EN --> VA[4 · Validation<br/>JSON Schema + no-text-lost coverage]
    VA --> DB[(PostgreSQL + pgvector)]
    DB -->|confidence below 60%| RV[Human review<br/>approve / correct, audit trail]
    DB --> OUT[Export JSON / XML<br/>similar-component search]
```

| Stage | Package | What it does | AI? |
|---|---|---|---|
| Upload | `ingestion` | Saves the file, records it as PENDING, puts its id on Kafka and returns `202 Accepted` at once | No |
| Extraction | `extraction` | Reads layout: title, headings, paragraphs, lists, tables, pages. `DocumentExtractor` interface with a **local** (PDFBox + Apache POI) and an **Azure AI Document Intelligence** (`prebuilt-layout`) implementation | Azure: ML layout model |
| Structuring | `structuring` | Builds the Document → Section → Component tree with plain rules: drops page headers/footers, nests headings by level or numbering, merges list items | No (fast, predictable) |
| Enrichment | `enrichment` | Refines component types, adds tags (`topic:kyc`, `amount:₹1,00,000`, `regulation:SEBI/...`), detects document type, issuer, date and summary, and scores confidence | Rules by default; LLM via Spring AI structured output |
| Validation | `validation` | JSON Schema check ([`structured-document.v1.json`](src/main/resources/schemas/structured-document.v1.json)) and a "no text lost" coverage score | No |
| Review | `review` | Components below the confidence threshold wait for a reviewer to approve or correct; every action is audited | No |
| Storage | `storage` | PostgreSQL via JPA and Flyway; similar components by **pgvector** embeddings or **pg_trgm** text similarity | Optional embeddings |
| Export | `export` | The structured document as JSON or XML | No |

### Target output

```
Document   (title, type, issuer, date, summary, page count, text coverage)
 └── Section   (heading, level)
      └── Component   (type, content, table rows, page, confidence, tags, review status)
```

Example (shortened) from the sample circular:

```json
{
  "schemaVersion": "1.0",
  "documentType": "REGULATORY_CIRCULAR",
  "title": "Master Direction on Customer Due Diligence (Sample)",
  "date": "12 March 2026",
  "textCoverage": 1.0,
  "sections": [
    {
      "level": 1,
      "heading": "2. Definitions",
      "components": [
        { "type": "DEFINITION", "content": "“Customer” means a person who opens an account…",
          "page": 1, "confidence": 0.75, "tags": [], "reviewStatus": "AUTO_ACCEPTED" }
      ]
    }
  ]
}
```

## Run locally

**Prerequisites:** Java 21, Node.js 22, Docker Desktop (running) and Git.

```bash
git clone https://github.com/99mverma-git/docstruct-ai-spring.git
cd docstruct-ai-spring
```

**1. Start the backend** (terminal 1)

```bash
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
```

Spring Boot starts PostgreSQL (with pgvector) and Kafka from `docker-compose.yml` automatically, runs the Flyway migrations, and stops the containers again when the app stops.

**2. Start the UI** (terminal 2)

```bash
cd frontend
npm install                       # first time only
npm run dev
```

Open http://localhost:5173, go to **Upload** and drop in one of the fictional samples from [`samples/`](samples):

- `sample-regulatory-circular.docx`: a circular with definitions, requirements, a table and a disclaimer that goes to review
- `sample-fund-factsheet.pdf`: a two-page factsheet; shows how structure is rebuilt from a PDF's font sizes and spacing

Then open the document, look at its structure, try **Find similar**, export JSON or XML, and approve or correct components on the **Review** page. Every action appears in the document's audit trail.

### Optional: Azure AI Document Intelligence and an LLM

| To use | Set these environment variables |
|---|---|
| Azure AI Document Intelligence | `DOCSTRUCT_EXTRACTOR=azure`, `AZURE_DOCUMENT_INTELLIGENCE_ENDPOINT`, `AZURE_DOCUMENT_INTELLIGENCE_KEY` |
| LLM enrichment (OpenAI) | `DOCSTRUCT_ENRICHMENT=llm`, `DOCSTRUCT_CHAT_MODEL=openai`, `OPENAI_API_KEY` |
| Another OpenAI-compatible API (Groq, Ollama …) | the LLM variables above plus `OPENAI_BASE_URL` and `OPENAI_CHAT_MODEL` |
| Embedding-based similar search | `DOCSTRUCT_EMBEDDINGS=true`, `DOCSTRUCT_EMBEDDING_MODEL=openai` (plus the API key) |

If the LLM call fails, the document is enriched with rules instead and the reason is recorded, so processing never stops because of the AI. After changing settings, use **Reprocess** on a document to run it again. The dashboard shows which extractor and enricher are active.

## API

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/documents` | Upload a PDF or DOCX (`multipart/form-data`, field `file`); returns `202 Accepted` |
| `GET` | `/api/documents` | List documents with status and counts |
| `GET` | `/api/documents/{id}` | Full structured document |
| `GET` | `/api/documents/{id}/export?format=json\|xml` | Download the structured document |
| `GET` | `/api/documents/{id}/audit` | Audit trail |
| `POST` | `/api/documents/{id}/reprocess` | Run the pipeline again |
| `POST` | `/api/documents/{id}/mark-reviewed` | Clear document-level warnings after review |
| `DELETE` | `/api/documents/{id}` | Delete a document and its results |
| `GET` | `/api/review` | Components waiting for review |
| `POST` | `/api/components/{id}/approve` | Approve a component |
| `PUT` | `/api/components/{id}` | Correct a component's type, content and tags |
| `GET` | `/api/components/{id}/similar` | Similar components in other documents |
| `GET` | `/api/system/config` | Active extractor, enricher and thresholds |

Send an `X-User` header to record who acted in the audit trail (the UI sends the name typed in the sidebar). Errors are returned as RFC 9457 problem details.

## Tests

```bash
./mvnw verify                     # backend: unit tests + end-to-end tests (needs Docker)
cd frontend && npm run lint && npm run build
```

- **Unit tests** for each stage: extraction of both samples, structuring rules, enrichment rules, schema validation and coverage, XML export.
- **End-to-end tests** with Testcontainers (real PostgreSQL + pgvector and Kafka): upload → Kafka → full pipeline → review → audit → export, and similar-component search across documents.

## Project structure

```
src/main/java/com/docstruct/
├── common/        shared types: enums, settings, errors, text helpers
├── ingestion/     upload API, file storage, Kafka queue and worker, pipeline orchestration
├── extraction/    DocumentExtractor: local (PDFBox, POI) and Azure Document Intelligence
├── structuring/   rule-based section/component tree
├── enrichment/    rule-based and LLM (Spring AI) enrichers
├── validation/    JSON Schema check, text coverage check
├── review/        review queue, approve/correct, audit
├── storage/       JPA entities, repositories, audit service, similar search
├── export/        structured document view, JSON/XML export
└── system/        pipeline configuration endpoint
src/main/resources/
├── application.yml              all settings, overridable with environment variables
├── db/migration/                Flyway migrations (schema, pgvector, pg_trgm)
└── schemas/                     JSON Schema of the structured output
frontend/                        React + TypeScript UI (Vite)
samples/                         fictional sample documents
docker-compose.yml               local PostgreSQL + pgvector and Kafka
```

## Design decisions

- **AI only where it adds value.** Layout and structure come from deterministic code; AI is used for judgement (classification, tagging, summaries). This keeps processing cheap, fast and testable, and it still works when the AI is unavailable.
- **Swappable components behind interfaces.** `DocumentExtractor` and `DocumentEnricher` each have two implementations chosen by configuration, so a cloud service can be swapped for a local one without touching the pipeline.
- **The schema is the contract.** Every result is checked against a versioned JSON Schema before it is saved.
- **Measured, not assumed, quality.** Each document gets a text-coverage score, and low-confidence components go to a human instead of being trusted silently.
- **Background processing.** Uploads return immediately; Kafka decouples the API from slow extraction and LLM calls, and a crashed worker picks the message up again.
- **Slow work outside transactions.** Extraction and LLM calls run outside database transactions; only the final save is transactional.

## Roadmap

- [x] Spring Boot app, CI, React UI
- [x] PostgreSQL + pgvector and Kafka (Docker Compose)
- [x] Upload API and background processing
- [x] Extraction: local and Azure AI Document Intelligence
- [x] Structuring rules
- [x] Enrichment: rules and LLM (Spring AI structured output)
- [x] Validation, human review and audit trail
- [x] Storage, similar-component search, JSON/XML export
- [ ] Login and roles with Keycloak (OAuth 2.0)
- [ ] Evaluation report: field-level accuracy on a labelled document set
- [ ] Table detection in PDFs with the local extractor

## License

MIT
