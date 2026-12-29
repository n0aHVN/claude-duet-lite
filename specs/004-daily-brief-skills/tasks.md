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

---

# Extension: tasks T015 to T052

Design: [plan](plan.md#extension-the-brief-its-sources-and-the-second-skill), [data model](data-model.md),
[daily brief](contracts/daily-brief.md), [opening a source](contracts/open-source.md).

Paths: `J` = `backend/src/main/java/com/claudeduet`, `R` = `backend/src/main/resources`, `T` = `backend/src/test/java/com/claudeduet`.
Before each new Java class, write its class note `docs/class-notes/<package>/<Class>.md` with an example and link it in the index; this is part
of the task that creates the class. Tests come first in each phase. All test data is made up.

# CDL-53 Keep email that was read

## Phase 7: User Story 8 - Each email is read and ranked once (P1)

**Goal**: the Gmail connector uses kept emails. **Independent test**: open the same made-up email twice, delete it, disconnect.

- [X] T015 [P] [US8] Write tests in `T/persistence/PersistenceTests.java`: `KeptEmail` can be saved and read, is unique per user and Gmail ID, and its ranking fields are all set or all empty
- [X] T016 [P] [US8] Write tests in `T/connectors/gmail/KeptEmailsTests.java`: preview and text are not readable in the table, at most 10,000 characters are kept, another user's row is never returned, a row that cannot be decrypted counts as unknown, a ranking is returned only for the same rubric version, `expires_at` stays empty
- [X] T017 [P] [US8] Extend `T/connectors/gmail/` connector tests and `T/support/FakeGoogle.java`: a second search and a second opening load no details again, a new email is found, `unread` is current, a deleted or trashed email is not found and its row is gone, spam is never kept, Google unreachable fails as before
- [X] T018 [P] [US8] Extend `T/api/DisconnectTests.java`: disconnecting deletes all kept emails of the user, and a read that ends after it leaves none
- [X] T019 [US8] Write `R/db/migration/V6__email.sql` and create `J/persistence/KeptEmail.java` with `KeptEmailRepository.java` by data-model.md: `KeptEmail.user_id`, `KeptEmail.gmail_message_id`, `KeptEmail.gmail_thread_id`, `KeptEmail.sender`, `KeptEmail.subject`, `KeptEmail.received_at`, `KeptEmail.encrypted_preview`, `KeptEmail.encrypted_text`, `KeptEmail.text_cut`, `KeptEmail.priority`, `KeptEmail.priority_reason`, `KeptEmail.uncertain`, `KeptEmail.suspicious`, `KeptEmail.quote_start`, `KeptEmail.quote_length`, `KeptEmail.rubric_version`, `KeptEmail.first_read_at`, `KeptEmail.expires_at`
- [X] T020 [US8] Create `J/connectors/gmail/KeptEmails.java`: find, keep a preview, keep a text, delete, read and save a ranking; encrypts with `TokenCipher` (R10, R16)
- [X] T021 [US8] Use it in `J/connectors/gmail/GmailConnector.java` (R9, R10): known emails from the table, `format=minimal` before a kept text is used, rows written after `GoogleCalls.read` returned
- [X] T022 [US8] Delete the rows in `J/security/GoogleConnectionService.java` when Google is disconnected
- [X] T023 [US8] Run `.\mvnw.cmd verify`; update `docs/03-architecture.md`, `docs/04-data-model.md`, `docs/06-security.md`, ADR 0011 and the changed class notes; tick CDL-53 in `docs/backlog.md` and close it in Jira

# CDL-16 Daily brief

## Phase 8: User Story 4 - My daily brief (P1)

**Goal**: "Prepare my daily brief" works in the chat. **Independent test**: a made-up mailbox and calendar; then each source failing, then both.

- [X] T024 [P] [US4] Write tests in `T/workflows/BriefFactsTests.java`: order, clashes, no end time, all-day events, meetings that are over, the period from 12:00 of the day before, all in the user's time zone
- [X] T025 [P] [US4] Write tests in `T/workflows/BriefModelStagesTests.java` with a fake model: every rule of the two prompts in contracts/daily-brief.md, one correction, then failure
- [X] T026 [P] [US4] Write tests in `T/api/BriefTests.java` with `FakeGoogle` and `FakeModel`: complete brief with source numbers and evidence rows, one source missing, both missing, nothing found, more than 20 emails, a failed stage shows only its name and no later stage runs, a limit, no second ranking for known emails, a later question about an email of the brief, `STAGE` records without content
- [X] T027 [US4] Change `R/skills/morning-brief/SKILL.md` and its `references/` to version 2: the period of FR-015, meetings that are over, and that the app numbers the sources; adapt `T/skills/SkillLibraryTests.java`
- [X] T028 [P] [US4] Write the prompts `R/prompts/email-ranking/v1/` and `R/prompts/brief-writing/v1/` by contracts/daily-brief.md, and add both names to the agent model in `J/llm/OpenRouterClient.java`
- [X] T029 [US4] Create `J/workflows/BriefFacts.java`: labels, order, clashes, over, the period (R12, R13)
- [X] T030 [US4] Create `J/workflows/EmailRanker.java` with its checks and the kept rankings (R11, R16)
- [X] T031 [US4] Create `J/workflows/BriefWriter.java` with its checks, and `J/workflows/BriefText.java`, which builds the text and the numbered sources in English and Vietnamese (R13)
- [X] T032 [US4] Create `J/workflows/BriefWorkflow.java`: the five stages through `ToolExecutor` and `SkillService`, a `STAGE` span for each, the exits of the contract
- [X] T033 [US4] Run it for the pattern `WORKFLOW` in `J/routing/RunService.java`, and show the new stop reason `STAGE_FAILED` in `frontend/lib/conversation.ts` with its test
- [X] T034 [P] [US4] Draw the stages, checks and exits in `docs/diagrams/daily-brief-workflow.md` (Mermaid) and link it in `docs/03-architecture.md` (FR-024)
- [X] T035 [US4] Run all tests; update `docs/05-api-spec.md`, `docs/08-test-and-evaluation-plan.md` and the class notes; tick CDL-16 in `docs/backlog.md` and close it in Jira

**Checkpoint**: the main demo works.

# CDL-33 Second Skill and Skill release

## Phase 9: User Story 7 - A second Skill for questions about one meeting (P3)

**Goal**: the agent follows the right Skill. **Independent test**: the labelled requests; five questions with and without the Skill.

- [X] T036 [P] [US7] Extend `T/harness/AgentLoopTests.java` and `T/skills/SkillLibraryTests.java`: the chosen procedure is in the prompt, none is there without a Skill, a failed choice does not stop the run, tools and limits stay the same, owner and scope are required
- [X] T037 [US7] Write `R/skills/meeting-investigation/SKILL.md` (FR-037, FR-038), add owner and scope to both Skills, check them in `J/skills/SkillLibrary.java`, and write a `CHANGELOG.md` for each Skill
- [X] T038 [US7] Write `R/prompts/agent-step/v2/` with a place for the procedure, and let `J/harness/AgentLoop.java` choose and load a Skill before its first step (R19)
- [X] T039 [US7] Write `evaluation/skill-triggers/two-skills/cases.json` with at least 20 requests, and extend `J/evaluation/SkillTriggers.java` with its tests: precision and recall for each Skill and a table of confusions
- [X] T040 [US7] Run the choice once with a real model; if a Skill is below 7 of 10, change the descriptions once and run again; keep both descriptions and reports in `evaluation/skill-triggers/two-skills/`
- [X] T041 [US7] Answer five made-up meeting questions with and without the Skill in `T/live/LiveAgentTests.java` and write the difference to `docs/08-test-and-evaluation-plan.md`
- [X] T042 [US7] Run all tests, update the class notes, tick what is met of CDL-33 in `docs/backlog.md`; the release through a pull request needs the user's yes, because it publishes the branch

# CDL-18 Opening a source

## Phase 10: User Story 6 - Check where a statement comes from (P2)

**Goal**: one click shows the passage. **Independent test**: open a good source, a deleted email, an unknown one, one of another user.

- [X] T043 [P] [US6] Complete the tests in `T/grounding/PassagesTests.java` (words found with other white space, not found, several, at the end of the text) and extend `T/harness/AgentLoopTests.java` (an opened email without a proven quote goes back once, then `INSUFFICIENT_EVIDENCE`)
- [X] T044 [P] [US6] Write tests in `T/api/SourceTests.java` for every row of contracts/open-source.md: exactly the passage, preview only, event, gone, unavailable, unknown and foreign source with the same answer, and the count of each kind of "no result" from the table `run`
- [X] T045 [US6] Write `R/db/migration/V7__evidence_passage.sql` and create `J/persistence/EvidencePassage.java` with its repository by data-model.md: `EvidencePassage.run_id`, `EvidencePassage.position`, `EvidencePassage.start`, `EvidencePassage.length`; save them with the evidence through `J/harness/Outcome.java` and `J/routing/RunService.java`
- [X] T046 [US6] Use `J/grounding/Passages.java` (created in CDL-16, because the ranking needs it), write `R/prompts/agent-answer/v2/` and use both in `J/harness/AgentLoop.java`; the brief saves the passages of its rankings (R17)
- [X] T047 [US6] Create `J/api/SourceController.java`, allow the owner's read after the end in `J/mcp/ToolExecutor.java`, and return `sources` from `J/api/RunController.java` and the conversation (R18)
- [X] T048 [US6] Show the sources as a list that opens in `frontend/components/Chat.tsx`, with the rules in `frontend/lib/` and their tests: loading, gone, unavailable, plain text only, link to Gmail
- [X] T049 [US6] Run all tests; update `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, the query for "no result" in `docs/09-runbook.md` and the class notes; tick CDL-18 in `docs/backlog.md` and close it in Jira

# CDL-19 Email priority

## Phase 11: User Story 5 - Why an email matters (P2)

**Goal**: rankings that can be trusted, also outside the brief. **Independent test**: 10 made-up emails with a known priority.

- [X] T050 [US5] Add the workflow `urgent-emails` to `J/routing/WorkflowRegistry.java` and `BriefWorkflow`, with `R/prompts/request-analysis/v4/` (R15); tests in `T/api/BriefTests.java`: emails only, no calendar read, same ranking as the brief, nothing urgent, an uncertain and a suspicious email, an email that sets its own priority
- [X] T051 [US5] Write `evaluation/email-priority/cases.json` with 10 made-up emails, five of them marked as the examples for CDL-34, and `J/evaluation/PriorityCases.java`; run it once with a real model (SC-009), and the routing cases once with v4

## Phase 12: End of the extension

- [X] T052 Run the hand test of [quickstart.md](quickstart.md) with the user, note the time of the brief (SC-008), write the results to `docs/08-test-and-evaluation-plan.md`, tick CDL-19 in `docs/backlog.md` and close it in Jira

## Dependencies of the extension

```text
CDL-53 → CDL-16 → CDL-33
              └──→ CDL-18 → CDL-19
```

- CDL-33 needs only the agent and the Skill library; it comes before CDL-18 because of the plan in the backlog.
- T038 and T046 change `AgentLoop.java`, so they run one after the other.
- **At the same time**: T015 to T018; T024 to T026 and T028; T043 and T044.

## Strategy

CDL-53 and CDL-16 are the smallest useful part: after T035 the daily brief can be shown. Each later ticket adds one thing and can be left out.
