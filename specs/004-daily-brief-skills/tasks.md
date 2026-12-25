# Tasks: Daily Brief Skills

**Input**: Design documents from `specs/004-daily-brief-skills/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/)

**Tests**: Included, because SC-004 and constitution principle VI require them. No automated test calls a real model.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[Story]**: US1 to US3, all CDL-13
- "R1" to "R8" are the decisions in [research.md](research.md)

---

## Phase 1: Setup

- [X] T001 Create the package `skills` with its responsibility in `backend/src/main/java/com/claudeduet/skills/package-info.java` and add it to the module table in `docs/03-architecture.md`

---

## Phase 2: Foundational

No shared work: the prompt files, the checked call and the `span` table exist (spec 001 and 002).

---

## Phase 3: User Story 1 - A written procedure for the daily brief (Priority: P1) MVP

**Goal**: A valid `morning-brief` Skill that the app checks when it starts

**Independent Test**: The Skill passes the form check and covers every point of FR-002 and FR-003

- [X] T002 [P] [US1] Write library tests (valid Skill, wrong or different name, missing or long description, no version, unknown tool, 500 lines, missing linked file, two Skills with one name, no Skill) in `backend/src/test/java/com/claudeduet/skills/SkillLibraryTests.java`
- [X] T003 [P] [US1] Write the procedure in `backend/src/main/resources/skills/morning-brief/SKILL.md`, the rubric in `backend/src/main/resources/skills/morning-brief/references/priority-rubric.md` and the output format in `backend/src/main/resources/skills/morning-brief/references/output-format.md`, per contracts/skill-format.md
- [X] T004 [US1] Find and check all Skills at the start, and give out main text and listed files, in `backend/src/main/java/com/claudeduet/skills/Skill.java` and `backend/src/main/java/com/claudeduet/skills/SkillLibrary.java`, per R1, R2, R3 and R6

**Checkpoint**: the app starts with one checked Skill

---

## Phase 4: User Story 2 - Load the procedure only when it is needed (Priority: P2)

**Goal**: One record that shows found, selected, loaded and file read

**Independent Test**: The records of a run with and without a Skill

- [X] T005 [P] [US2] Write record tests (all four steps in order, no Skill needed, refused file, wrong order refused, no text recorded, no permission changed) in `backend/src/test/java/com/claudeduet/skills/SkillSessionTests.java`
- [X] T006 [US2] Guard the order of the steps and record each one in `backend/src/main/java/com/claudeduet/skills/SkillSession.java` and `backend/src/main/java/com/claudeduet/skills/SkillService.java`, per R7 and data-model.md `span.name`, `span.outcome`, `span.error_code`, `span.sanitized_args`
- [X] T007 [US2] Let a registered workflow name its Skill in `backend/src/main/java/com/claudeduet/routing/WorkflowRegistry.java`, per R4, and test in `backend/src/test/java/com/claudeduet/routing/WorkflowRegistryTests.java` that each named Skill exists and needs no capability that the workflow lacks

**Checkpoint**: CDL-16 can load the procedure for the daily brief

---

## Phase 5: User Story 3 - Choose the right Skill (Priority: P3)

**Goal**: The right choice for at least 9 of 10 requests in each group

**Independent Test**: The trigger steps in [quickstart.md](quickstart.md)

- [X] T008 [P] [US3] Write choice tests (Skill, `none`, unknown name corrected once and then rejected, only names and descriptions sent, instructions in the request, failed call) in `backend/src/test/java/com/claudeduet/skills/SkillSelectorTests.java`
- [X] T009 [P] [US3] Write the prompt and schema in `backend/src/main/resources/prompts/skill-selection/v1/`, per R5 and contracts/skill-format.md
- [X] T010 [US3] Choose a Skill with the checked call in `backend/src/main/java/com/claudeduet/skills/SkillSelector.java` and use it from `backend/src/main/java/com/claudeduet/skills/SkillSession.java`
- [X] T011 [P] [US3] Label 10 requests that should and 10 that should not select `morning-brief`, with similar and Vietnamese ones, in `evaluation/skill-triggers/cases.json`
- [X] T012 [US3] Run the cases and report wrong choices, precision and recall in `backend/src/main/java/com/claudeduet/evaluation/SkillTriggers.java`, with tests in `backend/src/test/java/com/claudeduet/evaluation/SkillTriggersTests.java`, per R8, and describe the command in `docs/09-runbook.md`
- [X] T013 [US3] Run the cases with a real model, review each wrong choice, and save `evaluation/skill-triggers/report.log` (needs the owner's key)

**Checkpoint**: the trigger criterion of CDL-13 is measured

---

## Phase 6: Polish and cross-cutting checks

- [X] T014 Run [quickstart.md](quickstart.md), record the results in `docs/08-test-and-evaluation-plan.md`, tick the CDL-13 criteria in `docs/backlog.md`, and move the ticket in Jira

---

## Dependencies & Execution Order

```text
Setup → US1 → US2 → US3 → Polish
```

- US2 loads the Skill that US1 finds. T010 extends the class of T006.
- T011 needs nothing. T013 waits for a working key and blocks only the last criterion.
- Inside a story, write the tests first, then build in the listed order.

## Parallel Examples

- **US1**: T002 and T003
- **US3**: T008, T009 and T011

## Implementation Strategy

1. US1 and US2 are enough for the daily brief (CDL-16), because its workflow names the Skill.
2. US3 proves that the description works and prepares CDL-33.
