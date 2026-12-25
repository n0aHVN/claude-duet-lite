# Tasks: Prompts and Routing

**Input**: Design documents from `specs/002-prompts-routing/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/)

**Tests**: Included, because SC-002 to SC-006 and constitution principle VI require them. No test calls a
real model.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[Story]**: US1 and US2 = CDL-12, US3 = CDL-14
- "R1" to "R9" are the decisions in [research.md](research.md)
- `[X]` tasks were coded on 2026-12-24 before this list existed and were checked against it afterwards

---

## Phase 1: Setup (CDL-12)

- [X] T001 Add `json-schema-validator` 3.0.9 to `backend/pom.xml` and the model settings to `backend/src/main/resources/application.properties` and `.env.example`, per R1 and R2

---

## Phase 2: Foundational (CDL-12, blocks all stories)

**Purpose**: Prompt files and the model client

- [X] T002 [P] Write prompt file tests (part order, escaped tags, no expansion inside values, missing and unexpected values, unknown version, stable hash) in `backend/src/test/java/com/claudeduet/llm/PromptTemplateTests.java`
- [X] T003 [P] Write client tests against a fake server (strict schema requested, tokens read, each failure cause, one call only, no key or text in messages, missing key) in `backend/src/test/java/com/claudeduet/llm/OpenRouterClientTests.java`
- [X] T004 Load, fill, escape and hash prompts in `backend/src/main/java/com/claudeduet/llm/PromptTemplate.java`, per R3
- [X] T005 Call OpenRouter once per request in `backend/src/main/java/com/claudeduet/llm/OpenRouterClient.java`, with `ModelClient.java` and `ModelException.java` beside it, per R1

**Checkpoint**: a prompt can be filled and sent; every failure has a clear cause

---

## Phase 3: User Story 1 - Turn one email into a checked record (Priority: P1, CDL-12) MVP

**Goal**: Five checked sample outputs by 26/12, 22:00

**Independent Test**: The sample steps in [quickstart.md](quickstart.md)

- [X] T006 [P] [US1] Write the prompt and schema, per contracts/email-analysis.md, in `backend/src/main/resources/prompts/email-analysis/v1/`
- [X] T007 [P] [US1] Write check tests (each step, each business rule, quotes with other line breaks) in `backend/src/test/java/com/claudeduet/llm/OutputValidatorTests.java`
- [X] T008 [P] [US1] Write correction tests (exact errors sent once, no third call, failed call not repeated) in `backend/src/test/java/com/claudeduet/llm/EmailAnalyzerTests.java`
- [X] T009 [US1] Check answers in `backend/src/main/java/com/claudeduet/llm/OutputValidator.java`, per R2
- [X] T010 [US1] Analyse one email with at most one correction in `backend/src/main/java/com/claudeduet/llm/EmailAnalyzer.java`
- [X] T011 [US1] Add five made-up emails with expected values in `evaluation/prompt-v1/emails/`, and the runner with its `check` mode and tests in `backend/src/main/java/com/claudeduet/evaluation/PromptSamples.java` and `backend/src/test/java/com/claudeduet/evaluation/PromptSamplesTests.java`
- [X] T012 [US1] Describe the sample command in `docs/09-runbook.md` and the files in `evaluation/prompt-v1/README.md`
- [X] T013 [US1] Run the samples with a real model, review every `MISMATCH`, and save `evaluation/prompt-v1/outputs/` and `evaluation/prompt-v1/validator.log` (needs the owner's key)

**Checkpoint**: hand-in 2 of the training program is ready

---

## Phase 4: User Story 2 - Describe a request before acting on it (Priority: P2, CDL-12)

**Goal**: A checked description of any request, and a record of every model call

**Independent Test**: Labelled descriptions pass or fail the check as expected

- [X] T014 [US2] Move the "call, check, correct once" loop from `backend/src/main/java/com/claudeduet/llm/EmailAnalyzer.java` into `backend/src/main/java/com/claudeduet/llm/CheckedCall.java`, and split the JSON and schema steps from the email rules in `backend/src/main/java/com/claudeduet/llm/OutputValidator.java`, per R4; existing tests must still pass
- [X] T015 [P] [US2] Write description tests (unregistered workflow or capability, subtask outside the listed capabilities, missing question, two requests, instructions inside the request) in `backend/src/test/java/com/claudeduet/routing/RequestAnalyzerTests.java`
- [X] T016 [P] [US2] Write the prompt and schema, per contracts/request-analysis.md, in `backend/src/main/resources/prompts/request-analysis/v1/`
- [X] T017 [US2] Register capabilities and the `daily-brief` workflow in `backend/src/main/java/com/claudeduet/routing/Capability.java` and `backend/src/main/java/com/claudeduet/routing/WorkflowRegistry.java`, per R6
- [X] T018 [US2] Describe a request, with the earlier request when it answers a question, in `backend/src/main/java/com/claudeduet/routing/RequestAnalyzer.java`
- [X] T019 [US2] Record one `MODEL_CALL` span per call and add up the run's totals in `backend/src/main/java/com/claudeduet/observability/ModelCallRecorder.java`, with tests in `backend/src/test/java/com/claudeduet/observability/ModelCallRecorderTests.java`, per R5 and data-model.md `span.name`, `span.outcome`, `span.error_code`, `span.sanitized_args`, `run.tokens`, `run.cost`

**Checkpoint**: CDL-12 is done when T013 is done too

---

## Phase 5: User Story 3 - Send each request down the simplest suitable path (Priority: P3, CDL-14)

**Goal**: Every request gets a recorded path, a question or a refusal

**Independent Test**: The routing table in [quickstart.md](quickstart.md)

- [X] T020 [US3] Create `backend/src/main/resources/db/migration/V3__routing.sql`, `backend/src/main/java/com/claudeduet/persistence/RouteDecision.java` and its repository, and change `backend/src/main/java/com/claudeduet/persistence/Run.java`, per data-model.md `run.previous_run_id`, `run.reply`, `run.stop_reason`, `run.prompt_version`, `run.model_id`, `route_decision.run_id`, `route_decision.recommended_pattern`, `route_decision.selected_pattern`, `route_decision.workflow`, `route_decision.confidence`, `route_decision.reason`; extend `backend/src/test/java/com/claudeduet/persistence/PersistenceTests.java`
- [X] T021 [P] [US3] Write labelled policy tests (all six paths, order of the rules, confidence at and below 0.7, each missing multi-agent condition, two requests, recommendation overruled) in `backend/src/test/java/com/claudeduet/routing/PolicyEngineTests.java`
- [X] T022 [US3] Select the pattern and write the reason in `backend/src/main/java/com/claudeduet/routing/PolicyEngine.java`, per R7
- [X] T023 [P] [US3] Write run tests (question, follow-up with the original request, refusal, pattern not available, model failure, invalid input, another user's run, signed out) in `backend/src/test/java/com/claudeduet/api/RunTests.java`, per contracts/rest-api.md
- [X] T024 [US3] Create, route and end a run in `backend/src/main/java/com/claudeduet/routing/RunService.java`, per R8, R9 and data-model.md `run.request`
- [X] T025 [US3] Add `POST /api/runs` in `backend/src/main/java/com/claudeduet/api/RunController.java`, per contracts/rest-api.md
- [X] T026 [US3] Add the autonomy level of each pattern and why routing comes before an orchestrator to `docs/adr/0003-workflow-single-agent-multi-agent.md` (FR-019)

**Checkpoint**: CDL-14 is done after the routing table is checked by hand

---

## Phase 6: Polish and cross-cutting checks

- [X] T027 Update `docs/03-architecture.md`, `docs/04-data-model.md` and `docs/05-api-spec.md` from planned to built for runs and routing
- [X] T028 Search logs, saved samples and the database for the key and email text (SC-007), and record the result in `docs/08-test-and-evaluation-plan.md`
- [X] T029 Run all of [quickstart.md](quickstart.md), tick the CDL-12 and CDL-14 criteria in `docs/backlog.md`, and move both tickets in Jira

---

## Dependencies & Execution Order

```text
Setup â†’ Foundational â†’ US1 (samples due 26/12) â†’ US2 â†’ US3 (CDL-14) â†’ Polish
```

- **US1** needs only the foundation. T013 waits for the owner's key and blocks nothing else.
- **US2** starts with T014, which touches US1's classes. T019 can be written before T020, because `span` exists.
- **US3** needs US2's description (T017, T018) and recorder (T019).
- Inside a story, write the tests first and see them fail, then build in the listed order.

## Parallel Examples

- **Foundational**: T002 and T003
- **US1**: T006, T007 and T008
- **US2**: T015 and T016
- **US3**: T021 and T023

## Implementation Strategy

1. **By 26/12, 22:00**: Phases 1 to 3. This is the MVP and the hand-in.
2. **Rest of 26/12**: Phase 4. Together with T013 it completes CDL-12.
3. **27/12**: Phase 5, then Phase 6.

---

## Phase 7: Convergence

- [X] T030 Make the read time limit of `backend/src/main/java/com/claudeduet/llm/OpenRouterClient.java` a setting and test an answer that comes too slowly in `backend/src/test/java/com/claudeduet/llm/OpenRouterClientTests.java` per SC-003 (partial)
