# DocStruct AI

[![CI](https://github.com/99mverma-git/docstruct-ai-spring/actions/workflows/ci.yml/badge.svg)](https://github.com/99mverma-git/docstruct-ai-spring/actions/workflows/ci.yml)

Turns **unstructured PDF and Word documents** into **structured, schema-driven components**, built with **Java 21, Spring Boot 4 and Spring AI**.

A document such as an RBI circular, a mutual fund factsheet or an annual report goes in. What comes out is a clean tree of sections and typed components (paragraphs, tables, lists, disclaimers, definitions, risk statements), each tagged with metadata and its source page, validated against our schema and exportable as JSON or XML. Stored components can be searched by meaning and reused across documents.

## Target output

```
Document   (title, type, issuer, date, summary)
 └── Section   (heading, level)
      └── Component   (type: paragraph | table | list | disclaimer | definition | risk statement ...)
           ├── content
           ├── metadata tags   (topic, entities, regulation referenced)
           └── source          (page number)
```

## How it will work

```mermaid
flowchart TD
    UP[Upload API] --> Q[Kafka queue]
    Q --> EX[Layout extraction<br/>Azure AI Document Intelligence]
    EX --> ST[Structuring<br/>Java rules build the section tree]
    ST --> EN[Enrichment<br/>Spring AI: classify, tag, summarise]
    EN --> VA[Validation<br/>JSON Schema + no text lost]
    VA -->|low confidence| RV[Human review + audit trail]
    VA -->|confident| DB[(PostgreSQL + pgvector)]
    RV -->|approved| DB
    DB --> OUT[Export JSON / XML<br/>similar-component search]
```

## Roadmap

- [x] **Step 1:** Basic Spring Boot application, package structure, CI
- [ ] **Step 2:** Local infrastructure: PostgreSQL + pgvector, Kafka (Docker Compose)
- [ ] **Step 3:** Upload API + background processing
- [ ] **Step 4:** Layout extraction with Azure AI Document Intelligence
- [ ] **Step 5:** Structuring rules (section tree)
- [ ] **Step 6:** LLM enrichment with Spring AI structured output
- [ ] **Step 7:** Validation + human review with audit trail
- [ ] **Step 8:** Storage, similar-component search, JSON/XML export
- [ ] **Step 9:** Security (Keycloak) and evaluation report

## Project structure

```
src/main/java/com/docstruct/
├── DocStructApplication.java   entry point
├── ingestion/     upload endpoints, queueing
├── extraction/    document layout extraction (Azure AI Document Intelligence)
├── structuring/   Java rules that build the section/component tree
├── enrichment/    Spring AI classification, tagging, summaries
├── validation/    JSON Schema checks, "no text lost" check
├── review/        human review queue, audit trail
├── storage/       PostgreSQL + pgvector persistence and search
└── export/        JSON / XML export APIs
```

## Run locally

**Prerequisites:** Java 21 and Git.

```bash
git clone https://github.com/99mverma-git/docstruct-ai-spring.git
cd docstruct-ai-spring
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
```

Then open:

- http://localhost:8080/actuator/health → `{"status":"UP"}`
- http://localhost:8080/actuator/info → app name, description and version

Run the tests:

```bash
./mvnw verify
```

## Tech stack (planned)

Java 21 · Spring Boot 4.1 · Spring AI · Azure AI Document Intelligence · Apache Kafka · PostgreSQL + pgvector · Keycloak · JUnit 5 · GitHub Actions

## License

MIT
