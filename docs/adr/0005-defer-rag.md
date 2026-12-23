# 0005. Defer RAG

Status: Superseded by [ADR 0008](0008-small-document-rag.md) (2026-12-23)

## Context
Gmail and Calendar are queried directly from the systems of record. There is no document corpus.

## Decision
No retrieval index, embeddings or `pgvector` in the MVP. RAG is reported as `NOT IN MVP / NOT EVALUATED`.

## Consequences
Less infrastructure. Revisit if private project documents must be searched.
