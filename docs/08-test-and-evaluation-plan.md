# Test and Evaluation Plan

Status: Draft. Sign-in, session, encryption and persistence tests exist (CDL-8). The evaluation set does not exist yet.

## Test levels
| Level | Tools | Covers |
|---|---|---|
| Unit | JUnit 5, Mockito | policy, schemas, limits, validators |
| Integration | Testcontainers | persistence, migrations, workflow with mocked connectors |
| Live smoke | manual | one Gmail and one Calendar read |
| Frontend | ESLint, build | one Playwright path if time permits |

## Dataset
≥20 labelled cases, ≥10% unanswerable, plus a holdout set. Includes empty results, missing fields, duplicates, connector failure, worker conflict, bad arguments, injection, approval denial and expiry, and every routing outcome.

## Measurements
| What | How | Ticket |
|---|---|---|
| Schema validity | ≥90% on the evaluation set | CDL-20 |
| Accuracy and abstention rate | Reported together | CDL-18, CDL-20 |
| Skill trigger precision and recall | ≥20 labelled prompts, with near misses | CDL-33 |
| Few-shot benefit | Two prompt versions, same holdout | CDL-34 |
| Effort level | At least two levels; lowest that passes | CDL-34 |
| Tool and argument accuracy | ≥20 labelled requests | CDL-34 |
| pass@k and pass^k | At least 3 real runs per case | CDL-34 |
| Retrieval | Recall@k; groundedness of answers | CDL-30 |
| Automatic score against people | 30–50 briefs graded by hand, never by a model | CDL-38 |
| Multi-agent benefit | Quality gain next to extra tokens | CDL-28 |

Pass thresholds for triggers, tool choice and pass^k still have to be agreed with the mentor.

## Graders
Code (schemas, citations, permissions), model (groundedness, completeness, isolated from the generator), human (30–50 briefs, CDL-38). Code checks always run before the model grader.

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
