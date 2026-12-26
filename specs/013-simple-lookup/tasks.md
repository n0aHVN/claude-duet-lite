# Tasks: Simple lookup

**Input**: Design documents from `specs/013-simple-lookup/` | **Ticket**: CDL-44

**Tests**: written before the code they check. Java paths are below `backend/src/main/java/com/claudeduet/`, tests below
`backend/src/test/java/com/claudeduet/`.

## Phase 1: Setup

- [X] T001 Add `app.time-zone` (contracts/lookup.md, Setting) to `backend/src/main/resources/application.properties` and a fixed zone to `backend/src/test/resources/application-test.properties`

## Phase 2: Foundational

- [X] T002 [P] Write the class notes `docs/class-notes/grounding/FoundEntries.md` and `docs/class-notes/harness/DirectLookup.md`, and link them in `docs/class-notes/README.md`
- [X] T003 [P] Write the prompt `backend/src/main/resources/prompts/lookup-arguments/v1/` (system.md, user.md, schema.json) with the fields of data-model.md: `Values.keywords`, `Values.sender`, `Values.from`, `Values.to`, `Values.unread_only`, `Values.max_results`
- [X] T004 [P] Write the prompt `backend/src/main/resources/prompts/lookup-answer/v1/` (system.md, user.md, schema.json) with the fields of data-model.md: `Answer.status`, `Answer.answer`, `Answer.source_ids`

## Phase 3: User Story 1 - Get a quick answer from my mail or calendar (P1)

**Goal**: one question, one tool call, an answer with source lines. **Independent test**: `LookupTests` for the latest
email and the meetings of today.

- [X] T005 [P] [US1] Write tests for entries, local times and source lines in `grounding/FoundEntriesTests.java`
- [X] T006 [P] [US1] Write tests in `harness/DirectLookupTests.java`: tool by source, values passed on, default periods, date and zone in the prompt, earlier messages, the sentence about more entries
- [X] T007 [US1] Create `grounding/FoundEntries.java` (data-model.md, Entry)
- [X] T008 [US1] Create `harness/DirectLookup.java` with the five steps, the checks of data-model.md `Values.from`, `Values.to`, `Values.max_results`, `Values.keywords`, `Values.sender` through the rules of the tool (research R2), and `Answer.status`, `Answer.answer`, `Answer.source_ids`
- [X] T009 [US1] Run `DIRECT_TOOL` in `routing/RunService.java`, with the text of the earlier messages from `routing/RequestAnalyzer.java`
- [X] T010 [US1] Use the routing model for both prompts in `llm/OpenRouterClient.java`, with a test in `llm/OpenRouterClientTests.java`
- [X] T011 [US1] Write whole runs in `api/LookupTests.java`: latest email, meetings of today, an answered question of the app; the other three patterns stay not available

## Phase 4: User Story 2 - Never get an invented answer (P1)

**Goal**: every other outcome has its own text. **Independent test**: each row of data-model.md, Outcomes.

- [X] T012 [US2] Write tests in `harness/DirectLookupTests.java` for each row of Outcomes, and for wrong values and wrong sources that are corrected once
- [X] T013 [US2] Add the outcomes to `harness/DirectLookup.java` with the texts of contracts/lookup.md
- [X] T014 [US2] Add whole runs to `api/LookupTests.java`: nothing found, Google fails, permission missing, invented source

## Phase 5: User Story 3 - Text in an email cannot take over (P1)

**Goal**: private text stays private and has no power. **Independent test**: an email with an instruction.

- [X] T015 [US3] Write tests in `api/LookupTests.java`: an instruction in an email causes no second call; no private text in log or trace
- [X] T016 [US3] Require zero data retention for `lookup-answer` in `llm/OpenRouterClient.java`, with its own message when no provider offers it, and tests in `llm/OpenRouterClientTests.java` (research R7)

## Phase 6: Polish

- [X] T017 Write `live/LiveLookupTests.java`: both prompts with the real model and made-up entries, also in Vietnamese and with an instruction in an email; run it
- [X] T018 [P] Update `docs/03-architecture.md`, `docs/05-api-spec.md`, `docs/06-security.md` (Data sent to third parties), `docs/08-test-and-evaluation-plan.md`, `docs/project-summary.md`, `README.md` where they say that lookups do not run, and the class notes of the changed classes
- [X] T019 Run the automated part of quickstart.md and record the result
- [X] T020 The user runs the part "By hand" of quickstart.md with the real mailbox and calendar; then check `span`, tick the CDL-44 criteria in `docs/backlog.md` and move the ticket to Done

## Dependencies

- T001 to T004 first. US1, then US2 and US3, which add to the same classes. T017 needs all stories. T020 is last.
- Tests of a story come before its code.

## Parallel examples

T003 and T004 are different prompts. T005 and T006 are different test files.

## Implementation strategy

US1 alone already answers a question, but it must not be used with real email before US2 and US3 are done.
