-- Turns on the pgvector extension, which adds the VECTOR column type.
-- Later steps store component embeddings in it to find similar components across documents.
CREATE EXTENSION IF NOT EXISTS vector;
