# Implementation Plan: Reliable model calls

**Branch**: `012-reliable-model-calls` (spec name; work is on `main`) | **Date**: 2026-12-25 | **Spec**: [spec.md](./spec.md)

## Summary

`CheckedCall`, the one class that all prompts go through, repeats a try after a temporary failure. A `RunBudget` that the
whole run shares says whether another try is allowed. `OpenRouterClient` still makes one attempt and asks a
`CircuitBreaker` for the model first. The waiting rules already used for Google move to a shared class.

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot 4, existing only. No retry library (see [research.md](./research.md), R1)

**Storage**: no database change; the try number goes into the JSON details of the existing span

**Testing**: JUnit with a stand-in for the model, a local HTTP server and a clock that the test moves; Testcontainers for
the run

**Target Platform**: local Windows PC

**Project Type**: web application (backend only in this feature)

**Performance Goals**: no extra waiting when the first try works; under 1 second while a model is paused

**Constraints**: a run ends within 140 s because the page waits 150 s; one attempt takes at most 65 s (5 s to connect,
60 s for the answer)

**Scale/Scope**: one user, one process, two or three models

## Constitution Check

Checked before research and again after design: **pass, no exceptions**.

| Principle | How the design meets it |
|---|---|
| I. Simplest pattern | One loop, one budget, one breaker; no library, no fallback chain |
| II. Backend decides | The model has no influence on tries, waits or limits |
| III. Determinism | Limits in code; one correction as before; rejected calls and side effects are never repeated |
| IV. Evidence | After the last try the run says that it failed; nothing is invented |
| V. Defence in depth | Schema and rule checks stay the same for every try |
| VI. Evaluation | Every rule has a failure test; the evaluation set stays comparable because failed tries are no answers |
| Non-negotiables | Bounded execution gets stronger; no key, prompt or answer in messages or traces |

## Project Structure

### Documentation (this feature)

```text
specs/012-reliable-model-calls/
├── spec.md, plan.md, research.md, data-model.md, quickstart.md
├── checklists/requirements.md
├── contracts/settings-and-trace.md
└── tasks.md            # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/com/claudeduet/common/Backoff.java           # new: growing waits, Retry-After
backend/src/main/java/com/claudeduet/connectors/GoogleCalls.java   # uses Backoff, same behaviour
backend/src/main/java/com/claudeduet/llm/RunBudget.java            # new: extra tries and time of one run
backend/src/main/java/com/claudeduet/llm/RunBudgets.java           # new: reads the settings, starts a budget
backend/src/main/java/com/claudeduet/llm/CircuitBreaker.java       # new: pauses one model
backend/src/main/java/com/claudeduet/llm/                          # CheckedCall, ModelClient, ModelException,
                                                                   # ModelCallListener, OpenRouterClient
backend/src/main/java/com/claudeduet/observability/ModelCallRecorder.java
backend/src/main/java/com/claudeduet/routing/                      # RequestAnalyzer, RunService
backend/src/main/java/com/claudeduet/evaluation/                   # programs start without the pause
backend/src/main/resources/application.properties
docs/class-notes/                                                  # a note before each new class
```

**Structure Decision**: the retry loop is in `CheckedCall` and not in the client, because only there the result of each
try can be recorded and the budget of the run is known. The breaker is in the client, because that is one shared object,
while a `CheckedCall` exists for each prompt.

## Risks

- A provider may charge for a failed try. The limit is 4 extra tries in a run.
- After a full timeout of 65 s only one more try fits into 140 s. This is wanted: the page must get an answer.
- Values are first guesses. CDL-46 compares them with real runs.

## Complexity Tracking

None.
