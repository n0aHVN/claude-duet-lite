# Tasks: A model for each kind of work

**Input**: Design documents from `specs/010-model-per-task/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/)

**Tests**: Included, because constitution principle VI requires them. No automated test calls a real model.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[Story]**: US1 or US2, both CDL-41
- "R1" to "R5" are the decisions in [research.md](research.md)

---

## Phase 1: Setup

No task: no dependency is added.

## Phase 2: Foundational

No task: both stories build on finished code of specs 002 and 008.

---

## Phase 3: User Story 1 - Choose the model for each kind of work (Priority: P1) MVP

**Goal**: Routing, email and the rest can use different models, by configuration only

**Independent Test**: Three different names, one call of each kind; the right model is asked each time

- [X] T001 [P] [US1] Write client tests (model per prompt, blank own model, no usable model sends nothing, failed call sends one request and keeps its model) in `backend/src/test/java/com/claudeduet/llm/OpenRouterClientTests.java`
- [X] T002 [P] [US1] Write a test of the starting values of FR-004 and of the prompt names in the lookup in `backend/src/test/java/com/claudeduet/llm/ModelSettingsTests.java`
- [X] T003 [US1] Look up the model by prompt name in `backend/src/main/java/com/claudeduet/llm/OpenRouterClient.java`, `backend/src/main/java/com/claudeduet/llm/ModelClient.java` and `backend/src/main/java/com/claudeduet/llm/CheckedCall.java`, per R1 and data-model.md `ModelSetup.default`, `ModelSetup.routing`, `ModelSetup.email`
- [X] T004 [US1] Add the settings with their starting values to `backend/src/main/resources/application.properties` and describe them in `.env.example`, per R2 and contracts/settings-and-command.md
- [X] T005 [US1] Check through the whole app that a run's call record names the routing model, also after a failure, in `backend/src/test/java/com/claudeduet/api/RunTests.java`

**Checkpoint**: the app uses Solar for routing and Skill choice

---

## Phase 4: User Story 2 - Compare two model setups (Priority: P2)

**Goal**: Results of a second model setup next to the baseline

**Independent Test**: A run with a name writes its own folder and leaves the baseline unchanged

- [X] T006 [P] [US2] Write tests (own folder per name, baseline unchanged, refused names, model per task, warning only within one task) in `backend/src/test/java/com/claudeduet/evaluation/EvaluationTests.java`
- [X] T007 [US2] Read the run name from the command line and use its folder in `backend/src/main/java/com/claudeduet/evaluation/Evaluation.java`, per R4 and data-model.md `EvaluationRun.name`, `EvaluationRun.folder`
- [X] T008 [US2] Show the model per task in `backend/src/main/java/com/claudeduet/evaluation/EvaluationReport.java`, per R5

**Checkpoint**: two reports can stand next to each other

---

## Phase 5: Polish

- [X] T009 [P] Update settings, command and model choice in `docs/09-runbook.md`, `docs/03-architecture.md`, `docs/06-security.md`, `docs/adr/0009-model-per-task.md` and `evaluation/README.md`
- [X] T010 Run all backend tests and grade the free baseline again: same numbers (SC-004)
- [X] T011 Run the 31 cases with Solar into `evaluation/baseline-solar/` and review every wrong tuning case (needs the owner's key and credit)
- [X] T012 Compare both models in one table in `docs/08-test-and-evaluation-plan.md`, tick the CDL-41 criteria in `docs/backlog.md`, and move the ticket in Jira

## Dependencies

- US2 does not need US1 for its code, but T011 needs both.
- Within a story: tests first, then code. T003 before T004 and T005.
- T011 waits for credit on the owner's account. It blocks only T012.

## Parallel example

T001 and T002 (different test files); T006 at the same time as User Story 1.

## Implementation strategy

User Story 1 alone already gives the owner what was asked. Then User Story 2, then the paid run.
