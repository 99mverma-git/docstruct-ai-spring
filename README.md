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
- [x] **UI:** React + TypeScript frontend with backend status dashboard
- [x] **Step 2:** Local infrastructure: PostgreSQL + pgvector, Kafka (Docker Compose)
- [ ] **Step 3:** Upload API + background processing
- [ ] **Step 4:** Layout extraction with Azure AI Document Intelligence
- [ ] **Step 5:** Structuring rules (section tree)
- [ ] **Step 6:** LLM enrichment with Spring AI structured output
- [ ] **Step 7:** Validation + human review with audit trail
- [ ] **Step 8:** Storage, similar-component search, JSON/XML export
- [ ] **Step 9:** Security (Keycloak) and evaluation report

## Project structure

```
frontend/                       React + TypeScript UI (Vite)
├── src/api/       typed calls to the backend
├── src/components/ layout, status badge, shared pieces
└── src/pages/     Dashboard, Upload, Documents, Review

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

src/main/resources/
├── application.yml             configuration (overridable with environment variables)
└── db/migration/               Flyway SQL migrations
docker-compose.yml              local PostgreSQL + pgvector and Kafka
.env.example                    template for environment variables (copy to .env)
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

Spring Boot starts PostgreSQL (with pgvector) and Kafka from `docker-compose.yml` automatically, runs the Flyway migrations, and stops the containers again when the app stops. The database data is kept in a Docker volume between runs.

Backend endpoints:

- http://localhost:8080/actuator/health → `"status":"UP"` with a `db` component
- http://localhost:8080/actuator/info → app name, description and version

**2. Start the UI** (terminal 2)

```bash
cd frontend
npm install                       # first time only
npm run dev
```

Open http://localhost:5173. The dashboard shows live backend status and refreshes every 10 seconds. During development Vite forwards `/actuator` and `/api` calls to the backend on port 8080, so no CORS setup is needed.

**Run the checks**

```bash
./mvnw verify                     # backend tests (needs Docker: Testcontainers starts PostgreSQL and Kafka)
cd frontend && npm run lint && npm run build   # UI lint, type-check and build
```

## Tech stack (planned)

Java 21 · Spring Boot 4.1 · React 19 + TypeScript (Vite) · Spring AI · Azure AI Document Intelligence · Apache Kafka · PostgreSQL + pgvector · Keycloak · JUnit 5 · GitHub Actions

## License

MIT
