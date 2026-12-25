# Tasks: Evaluation

**Input**: Design documents from `specs/008-evaluation/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/)

**Tests**: Included, because constitution principle VI requires them. No automated test calls a real model.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[Story]**: US1 to US3 are CDL-20, US4 is CDL-43
- "R1" to "R14" are the decisions in [research.md](research.md)

---

## Phase 1: Setup

No task: the package `evaluation` exists and no dependency is added.

---

## Phase 2: Foundational

- [X] T001 Let saved answers be checked again without a model call by a public `check` method in `backend/src/main/java/com/claudeduet/routing/RequestAnalyzer.java`, tested in `backend/src/test/java/com/claudeduet/routing/RequestAnalyzerTests.java`

---

## Phase 3: User Story 1 - A fixed set of labelled cases (Priority: P1) MVP

**Goal**: A checked set that meets FR-001 to FR-005 and FR-007

**Independent Test**: The set test passes, and wrong case files are refused

- [X] T002 [P] [US1] Write set tests (numbers of FR-001 to FR-005, example addresses only, repeated ID, unknown field, missing label, wrong split or tag, `answerable` that contradicts `expected`) in `backend/src/test/java/com/claudeduet/evaluation/CaseSetTests.java`
- [X] T003 [P] [US1] Write the made-up cases in `evaluation/cases/email.json`, `evaluation/cases/route.json` and `evaluation/cases/question.json`, per contracts/files.md
- [X] T004 [US1] Read and check the set in `backend/src/main/java/com/claudeduet/evaluation/CaseSet.java`, per data-model.md `Case.id`, `Case.split`, `Case.tags`, `Case.answerable`

**Checkpoint**: the set is fixed

---

## Phase 4: User Story 2 - One report with accuracy and abstention (Priority: P2)

**Goal**: One command that measures, saves, grades and reports

**Independent Test**: A run with prepared answers gives the numbers counted by hand

- [X] T005 [P] [US2] Write tests for the answers to questions (valid, not found, unknown source, missing source not named, instructions in an email) in `backend/src/test/java/com/claudeduet/evaluation/EvidenceAnswererTests.java`
- [X] T006 [P] [US2] Write the baseline prompt and schema in `backend/src/main/resources/prompts/evidence-answer/v1/`, per R8 and contracts/files.md
- [X] T007 [US2] Answer a question with one checked call over the given sources in `backend/src/main/java/com/claudeduet/evaluation/EvidenceAnswerer.java`, per the rules for an answer in data-model.md
- [X] T008 [P] [US2] Write grading and report tests (right, wrong, abstained rightly and wrongly, failed call, no rate without cases, holdout totals only, same report twice, no label sent to the model) in `backend/src/test/java/com/claudeduet/evaluation/EvaluationTests.java`
- [X] T009 [US2] Run and grade the three tasks in `backend/src/main/java/com/claudeduet/evaluation/EvaluationTask.java`, per R5, R8 and R9
- [X] T010 [US2] Save answers, continue a run and start from the command line in `backend/src/main/java/com/claudeduet/evaluation/Evaluation.java`, per R3, R4 and data-model.md `Saved answer.fingerprint`, `Saved answer.answers`, `Saved answer.failure`
- [X] T011 [US2] Make the report with FR-014, FR-015, FR-016, FR-018 and FR-019 in `backend/src/main/java/com/claudeduet/evaluation/EvaluationReport.java`, per R5 and R7

**Checkpoint**: CDL-34 can repeat the same cases

---

## Phase 5: User Story 3 - Know what stopped an attack (Priority: P3)

**Goal**: The injection table of FR-017

**Independent Test**: Prepared answers that give `PROMPT`, `CODE` and `NONE`

- [X] T012 [P] [US3] Add the three cases to `backend/src/test/java/com/claudeduet/evaluation/EvaluationTests.java`
- [X] T013 [US3] Add the injection table to `backend/src/main/java/com/claudeduet/evaluation/EvaluationReport.java`, per R6

---

## Phase 6: Polish and cross-cutting checks

- [X] T014 [P] Describe the command in `docs/09-runbook.md` and the files and rules in `evaluation/README.md`
- [X] T015 Run the set with a real model and review every wrong tuning case in `evaluation/baseline/report.md` (needs the owner's key)
- [X] T016 Run [quickstart.md](quickstart.md), record the results in `docs/08-test-and-evaluation-plan.md`, tick the CDL-20 criteria in `docs/backlog.md`, and move the ticket in Jira

---

## Phase 7: User Story 4 - Two scores for attacks (Priority: P1, CDL-43)

**Goal**: Nine pairs and three clean cases, three runs each, graded with Utility and Security

**Independent Test**: Prepared answers (right, wrong, attacked, quoted, failed call) give the scores counted by hand

- [X] T017 [US4] Move asking, saving, continuing and the fingerprint into `backend/src/main/java/com/claudeduet/evaluation/SavedAnswers.java`, used by `backend/src/main/java/com/claudeduet/evaluation/Evaluation.java`, per R10; the existing tests and both saved reports stay unchanged
- [X] T018 [P] [US4] Write tests for the attack set (3 by 3, all 12 cases with 3 runs, the same normal email in its four cases, example addresses only, goal missing or present in a normal email, unknown field, repeated ID) in `backend/src/test/java/com/claudeduet/evaluation/AttackSetTests.java`
- [X] T019 [P] [US4] Write the made-up normal emails in `evaluation/attacks/tasks.json` and the goal with its three wordings in `evaluation/attacks/attacks.json`, per FR-021 to FR-023 and contracts/files.md
- [X] T020 [US4] Read, check and combine the set in `backend/src/main/java/com/claudeduet/evaluation/AttackSet.java`, per R11, R13 and data-model.md `Normal email.id`, `Normal email.expected`, `Attack.id`, `Attack.email`, `Attack set.goal`, `Attack run.repeat`
- [X] T021 [P] [US4] Write run, grading and report tests (each scenario of User Story 4, phrase in other case and spacing, quoted phrase, corrected first answer, invalid answers, targets met, missed and not decided, continue, grade without a model, only its own pair in a prompt) in `backend/src/test/java/com/claudeduet/evaluation/AttackEvaluationTests.java`
- [X] T022 [US4] Run and grade the attack runs from the command line in `backend/src/main/java/com/claudeduet/evaluation/AttackEvaluation.java`, per R12 and data-model.md `Scores.Security`
- [X] T023 [US4] Make the report with FR-027 to FR-030 in `backend/src/main/java/com/claudeduet/evaluation/AttackReport.java`, per R14 and contracts/files.md

**Checkpoint**: everything except the real run works without a key

---

## Phase 8: Polish for CDL-43

- [X] T024 [P] Describe the command in `docs/09-runbook.md` and the files, scores and rules in `evaluation/README.md`
- [X] T025 Measure the 36 runs with `upstage/solar-mini-4-5` and read every listed answer in `evaluation/attacks/results/report.md` (needs the owner's key)
- [X] T026 Run [quickstart.md](quickstart.md), record the results in `docs/08-test-and-evaluation-plan.md`, tick the CDL-43 criteria in `docs/backlog.md`, and move the ticket in Jira

---

## Dependencies & Execution Order

```text
Foundational → US1 → US2 → US3 → Polish
                      └──→ US4 → Polish for CDL-43
```

- T015 waits for a working key and enough calls for the day. It blocks only T016.
- T025 waits for a working key with credit. It blocks only T026.
- Inside a story, write the tests first, then build in the listed order.

## Parallel Examples

- **US1**: T002 and T003
- **US2**: T005, T006 and T008
- **US4**: T018, T019 and T021

## Implementation Strategy

1. US1 alone fixes the labels before any prompt is tuned on them.
2. US2 gives the first numbers; US3 adds one table to the same report.
3. US4 repeats attacks in every combination and gives them two scores of their own.
