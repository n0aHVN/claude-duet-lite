# 0008. Small RAG over project documents

Status: Accepted (2026-12-23), postponed (2026-12-26): CDL-30 and CDL-39 are ideas and nothing is built. The decision applies again if they are scheduled. Replaces [ADR 0005](0005-defer-rag.md).

## Context
The training program requires retrieval to be shown in the project. Gmail and Calendar are still read live through their APIs, so they do not need an index. Questions about project plans and rules need another source.

## Decision
- A few made-up Markdown documents in the repository, including two versions that conflict.
- Split by heading, stored in PostgreSQL, found with its full-text keyword search. No embeddings, vector database or reranker.
- Search is a read-only tool that the agent may call again, up to a fixed limit.
- Answers cite chunk IDs. When nothing is found, the app says so.
- Upload of `.md` and `.txt` files is a separate, optional ticket (CDL-39).

## Consequences
- Keyword search misses different wording. Recall@k will show how often; embeddings are considered only if it is too low.
- For a handful of documents, sending everything would also work. CDL-30 records the comparison of corpus size, latency and injection surface.
- Document text is untrusted, like email text.
- Constitution amended to 2.1.0.
