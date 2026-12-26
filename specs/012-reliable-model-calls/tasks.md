# Tasks: Reliable model calls

**Input**: Design documents from `/specs/012-reliable-model-calls/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/settings-and-trace.md, quickstart.md

**Tests**: written before the code. Tests never call a real model.

**Class notes**: before each new Java class, its note in English is written in `docs/class-notes/` and linked in
`docs/class-notes/README.md`.

**Organization**: grouped by user story; all tasks belong to CDL-45.

Paths: `llm/`, `common/` and so on are under `backend/src/main/java/com/claudeduet/`, tests under
`backend/src/test/java/com/claudeduet/`.

## Phase 1: Setup

- [X] T001 Add the settings of contracts/settings-and-trace.md to `backend/src/main/resources/application.properties`, and a short first wait to `backend/src/test/resources/application-test.properties`

## Phase 2: Foundational (blocks all stories)

- [X] T002 [P] Write the class notes `docs/class-notes/common/Backoff.md`, `docs/class-notes/llm/RunBudget.md`, `docs/class-notes/llm/RunBudgets.md` and `docs/class-notes/llm/CircuitBreaker.md`, and link them in `docs/class-notes/README.md`
- [X] T003 Write tests for growing waits, the random part and reading `Retry-After` (seconds, date, past date, unreadable) in `common/BackoffTests.java`
- [X] T004 Create `common/Backoff.java` from the code in `connectors/GoogleCalls.java`, and let `connectors/GoogleCalls.java` use it; `connectors/GoogleCallsTests.java` passes unchanged

## Phase 3: User Story 1 - A short disturbance does not end my request (P1)

**Goal**: temporary failures are tried again, others are reported at once.

**Independent Test**: a stand-in fails twice with 429 and then answers; the request ends normally.

- [X] T005 [P] [US1] Write tests in `llm/OpenRouterClientTests.java`: `Retry-After` reaches the failure, 408 is temporary, still one attempt for each call
- [X] T006 [P] [US1] Write tests in `llm/CheckedCallTests.java`: 2 failures then an answer, 4 tries at most, one try for each other reason, one correction also after a retry, try numbers told to the listener; replace the old rule in `llm/EmailAnalyzerTests.java`
- [X] T007 [US1] Add the wait of the provider and the temporary reasons (data-model.md, Failure reasons) to `llm/ModelException.java`, and fill them in `llm/OpenRouterClient.java`
- [X] T008 [US1] Add the retry loop to `llm/CheckedCall.java` and the try number to `llm/ModelCallListener.java`, per research R2 to R4
- [X] T009 [US1] Store the try number in `observability/ModelCallRecorder.java`, with a test in `observability/ModelCallRecorderTests.java` (data-model.md, Span)

## Phase 4: User Story 2 - A request never waits without end (P1)

**Goal**: one budget of tries and time for the whole run.

**Independent Test**: with a clock that the test moves, no try starts that cannot end in time.

- [X] T010 [P] [US2] Write tests in `llm/RunBudgetTests.java`: 3 for each call, 4 for the run, time for the wait and the longest attempt, a long `Retry-After`
- [X] T011 [US2] Create `llm/RunBudget.java` and `llm/RunBudgets.java` (data-model.md, Run budget), and add the longest attempt to `llm/ModelClient.java` and `llm/OpenRouterClient.java`
- [X] T012 [US2] Use the budget in `llm/CheckedCall.java`, with the reason `OUT_OF_TIME` and no correction without time, with tests in `llm/CheckedCallTests.java` (research R5)
- [X] T013 [US2] Start one budget for each run in `routing/RunService.java`, pass it through `routing/RequestAnalyzer.java`, and end with `LIMIT_REACHED` for `OUT_OF_TIME`

## Phase 5: User Story 3 - A model that is down is left alone (P2)

**Goal**: 5 temporary failures in a row pause a model for 30 seconds.

**Independent Test**: after 5 failures the next request is answered without a call.

- [X] T014 [P] [US3] Write tests in `llm/CircuitBreakerTests.java` for every row of data-model.md, Model state, for two requests at the same time in the trial, and for the pause switched off
- [X] T015 [US3] Create `llm/CircuitBreaker.java` (data-model.md, Model state)
- [X] T016 [US3] Use one breaker for each model in `llm/OpenRouterClient.java`, with tests in `llm/OpenRouterClientTests.java`: paused without a request, other model not affected, rejected calls end the series
- [X] T017 [US3] Switch the pause off for the evaluation programs in `evaluation/Evaluation.java` and the other programs that start the same way (research R7)

## Phase 6: Polish

- [X] T018 Write `llm/ModelFailureTests.java`: whole runs through `POST /api/runs` against a local stand-in for OpenRouter, per quickstart.md step 3; no prompt, answer or key in log or trace
- [X] T019 [P] Update `docs/03-architecture.md` (retry and pause table), `docs/05-api-spec.md`, `docs/08-test-and-evaluation-plan.md`, `docs/09-runbook.md` and the class notes of the changed classes
- [X] T020 Run quickstart.md, record the result, tick the CDL-45 criteria in `docs/backlog.md`, and move the ticket to Done

## Dependencies

- T001 to T004 come first. US1 before US2 and US3, because both build on the retry loop. US2 and US3 do not need each other.
- Within a story: tests, then code. T018 needs all stories.

## Parallel example

T005 and T006 change different test files. T010 and T014 can be written at the same time.

## Implementation strategy

US1 with US2 is the smallest useful step: retries without limits must not be delivered. US3 follows. All of it closes CDL-45.
