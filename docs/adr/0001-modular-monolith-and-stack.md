# 0001. Modular monolith and stack

Status: Accepted (2026-12-23)

## Context
One developer and 40 hours. The controls must be explicit and testable.

## Decision
Java 21 + Spring Boot modular monolith, Next.js frontend, PostgreSQL with JPA and Flyway, OpenRouter for models.

Corrections to the original brief:
| Original brief says | We use |
|---|---|
| Spring Boot 3 | Spring Boot 4.2 (3.x is no longer offered by start.spring.io) |
| Prisma, Zod (Days 2, 6; section 5.1) | JPA + Flyway, Jackson + Jakarta Validation |
| `com/clauded uet` | `com.claudeduet` |
| `database/migrations` | `backend/src/main/resources/db/migration` (Flyway default) |

## Consequences
Simple to run and review. Some libraries and examples still assume Boot 3. No Redis, queues, `pgvector` or observability stack. Since 30/12/2026 there is one exception, [ADR 0016](0016-gmail-signals-through-pubsub.md).
