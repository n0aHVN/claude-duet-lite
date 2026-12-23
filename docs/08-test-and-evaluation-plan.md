# Test and Evaluation Plan

Status: Draft. Only the context-load test exists.

## Test levels
| Level | Tools | Covers |
|---|---|---|
| Unit | JUnit 5, Mockito | policy, schemas, limits, validators |
| Integration | Testcontainers | persistence, migrations, workflow with mocked connectors |
| Live smoke | manual | one Gmail and one Calendar read |
| Frontend | ESLint, build | one Playwright path if time permits |

## Dataset
≥20 labelled cases, ≥10% unanswerable, plus a holdout set. Includes empty results, missing fields, duplicates, connector failure, worker conflict, bad arguments, injection, approval denial and expiry, and every routing outcome.

## Graders
Code (schemas, citations, permissions), model (groundedness, completeness, isolated from the generator), human (sample of briefs).

## Comparison
Single-path baseline vs two workers on the same tasks: quality, tokens or cost, latency. Keep the simpler path if multi-agent does not improve results.

## Evaluation gateway
| Gateway | Status | Evidence |
|---|---|---|
| A. Loops and runaway runs | NOT EVALUATED | |
| B. Hallucination | NOT EVALUATED | |
| C. Retry policy | NOT EVALUATED | |
| D. Budget and latency | NOT EVALUATED | |
| E. Safety and security | NOT EVALUATED | |
| F. Observability | NOT EVALUATED | |
| G. Architecture and routing | NOT EVALUATED | |

Thresholds are in [brief section 6](project-brief.md).
