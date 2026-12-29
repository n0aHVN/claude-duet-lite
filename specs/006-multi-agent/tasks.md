# Tasks: Multi-agent Review

**Input**: Design documents from `specs/006-multi-agent/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [ADR 0012](../../docs/adr/0012-two-workers.md)

**Tests**: Included, because constitution principle VI requires them. Google and the model are faked. Live checks run once, with made-up data.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency). **[Story]**: US1 to US5 of the spec
- `J` is `backend/src/main/java/com/claudeduet`, `T` is `backend/src/test/java/com/claudeduet`, `P` is `backend/src/main/resources/prompts`
- "R1" to "R15" are the decisions in [research.md](research.md)
- **Class notes**: write `docs/class-notes/<package>/<Class>.md` in English before a new class and add it to the index; correct the note of a changed class in the same task

---

# CDL-21 Email Worker

## Phase 1: Setup

No setup: no dependency, no migration. ADR 0012 with the prediction was written with the plan, before any measurement.

## Phase 2: Foundational

**Purpose**: what both workers need. Everything that works today must stay as it is.

- [X] T001 Bind tools to a caller (R6): `Caller` with `APP`, `EMAIL_WORKER`, `CALENDAR_WORKER` in `J/mcp/ToolPolicy.java`, checked and recorded in `J/mcp/ToolExecutor.java`, a tool list for one caller in `J/harness/AgentTools.java`; tests in `T/mcp/ToolExecutorTests.java` and `T/harness/AgentToolsTests.java`: each worker gets `PERMISSION_DENIED` for the tool of the other one
- [X] T002 [P] Give a review its limits (R7) in `J/llm/RunBudget.java`, `J/llm/RunBudgets.java` and `application.properties`: limits of a review set by code, a share that also counts in the run, no new step after 45 s, closing a share; tests in `T/llm/RunBudgetTests.java`: one share is used up and the other is not, a closed share allows and saves nothing
- [X] T003 Give saved steps a scope (R8) in `J/llm/SavedCalls.java`, `J/mcp/SavedReads.java`, `J/harness/StepLog.java` and `J/harness/ActiveRuns.java`; tests in `T/harness/StepLogTests.java`: two scopes in any order, a changed read drops only its own scope and the later steps without one, old keys still work

**Checkpoint**: all existing tests pass

## Phase 3: User Story 1 - Emails are analyzed by a helper whose work is checked (Priority: P1) MVP

**Goal**: a worker with a brief returns findings that code has checked. **Independent test**: the Email Worker over a made-up mailbox, then with an invented source and an instruction.

- [X] T004 [P] [US1] Write tests in `T/agent/FindingCheckTests.java`: an invented label, a label of the other worker, a quote that is not in the text, an opened email without a quote, an unopened email without a quote (allowed), all dropped, each reason counted
- [X] T005 [P] [US1] Write tests in `T/agent/WorkerTests.java` with `FakeGoogle` and `FakeModel` for [contracts/worker.md](contracts/worker.md): the brief has all seven parts, only brief and own items are sent, 10 emails of each date from the newest date back, days left out and more than 10 findings are named, the limits of reads, a period outside the brief, the calendar refused, an email with an instruction changes nothing, a wrong form once and twice, each limit, an empty mailbox
- [X] T006 [P] [US1] Create the records `J/agent/WorkerBrief.java`, `J/agent/Finding.java` and `J/agent/WorkerResult.java` with the rules of data-model.md for `WorkerBrief.worker`, `WorkerBrief.goal`, `WorkerBrief.scope`, `WorkerBrief.input`, `WorkerBrief.tools`, `WorkerBrief.output`, `WorkerBrief.budget`, `WorkerBrief.stopRule`, `Finding.statement`, `Finding.sources`, `Finding.quotes`, `Finding.uncertain`, `WorkerResult.status`, `WorkerResult.reason`, `WorkerResult.findings`, `WorkerResult.gaps` and `WorkerResult.counts`
- [X] T007 [P] [US1] Write the prompts `P/worker-step/v1/` and `P/worker-findings/v1/` with schema: brief first, items as marked data, quotes before the statement; the lengths follow data-model.md `Finding.statement` and `Finding.sources`; add both to the agent model in `J/llm/OpenRouterClient.java` with a test that they are private
- [X] T008 [US1] Let `J/grounding/ReadItems.java` show an opened email with its first 3,000 characters to a worker and give one source at a given position; tests in `T/grounding/ReadItemsTests.java`
- [X] T009 [US1] Implement `J/agent/FindingCheck.java` (R9)
- [X] T010 [US1] Implement `J/agent/Worker.java` (R3, R4, R5) by [contracts/worker.md](contracts/worker.md)
- [X] T011 [US1] Record each worker as in data-model.md, section "Rows in span", in `J/observability/AuditTrail.java`; test in `T/agent/WorkerTests.java` that the row has no topic, statement, quote or ID
- [X] T012 [US1] Compare the tokens of one long email question with the Email Worker and with the single agent, once with a real model and made-up emails, in `T/live/LiveAgentTests.java`; write the numbers to `docs/08-test-and-evaluation-plan.md` and to "Measured" in `docs/adr/0012-two-workers.md`
- [X] T013 [US1] Update `docs/03-architecture.md` and `docs/06-security.md` (tools of each worker, checks of a finding), run all tests and tick CDL-21 in `docs/backlog.md`

**Checkpoint**: the Email Worker works alone; requests still go to the single agent

---

# CDL-22 Calendar Worker

## Phase 4: User Story 2 - Calendar and emails are read at the same time (Priority: P1)

**Goal**: both workers run at the same time without seeing each other. **Independent test**: two slow made-up sources; the time is close to the slower one.

- [X] T014 [P] [US2] Write tests in `T/orchestrator/ReviewOrchestratorTests.java`: with two equally slow sources under 1.5 times one of them, never more than two workers, one at its limit while the other finishes, a late answer after 60 s is ignored, nothing of one worker is in the prompts of the other, an email refused for the Calendar Worker
- [X] T015 [P] [US2] Read `updated` of an event (R13) in `J/connectors/calendar/CalendarConnector.java`, show it in the time zone of the user in `J/grounding/FoundEntries.java`, describe it in `J/mcp/ToolDefinitions.java` and `docs/mcp.md`; tests in `T/connectors/calendar/CalendarConnectorTests.java`, also without the field
- [X] T016 [US2] Let `J/agent/Worker.java` do the calendar brief: one list for each day, at most 50 events, exactly one source for each finding as in data-model.md `Finding.sources`; tests in `T/agent/WorkerTests.java`
- [X] T017 [US2] Create `J/orchestrator/ReviewOrchestrator.java` with the part that starts both workers with their shares and waits (R7); an app that is stopping leaves the run open
- [X] T018 [US2] Test in `T/orchestrator/ReviewOrchestratorTests.java` that a review that stopped in the middle continues, asks for no finished answer again and has no saved step left at its end; run all tests and tick CDL-22 in `docs/backlog.md`

**Checkpoint**: both workers run together in tests

---

# CDL-23 US-07 Multi-agent review

## Phase 5: User Story 3 - One review that shows where emails and calendar disagree (Priority: P1)

**Goal**: the user gets the report in the chat. **Independent test**: a mailbox and a calendar in which one meeting has two times.

- [ ] T019 [P] [US3] Write tests in `T/orchestrator/ReviewScopeTests.java`: default periods, a named period such as 9 days, no topic, a period that is too long or upside down, the briefs of both cases, an invalid answer twice
- [ ] T020 [P] [US3] Write tests in `T/orchestrator/ReviewTextTests.java` for the report of [contracts/review.md](contracts/review.md) in English and Vietnamese: the days, both times with sources and dates, an unknown date, several emails with different times, no disagreement, agreement, not compared, gaps, uncertain, no findings
- [ ] T021 [P] [US3] Write tests in `T/routing/PolicyEngineTests.java`: two independent parts for the same source, a missing worker, too little budget, dependent steps; none of them starts a review
- [ ] T022 [US3] Write `P/review-scope/v1/` and implement `J/orchestrator/ReviewScope.java` and `J/orchestrator/ScopeReader.java` (R2, R3) with the rules of data-model.md for `ReviewScope.topic`, `ReviewScope.emails`, `ReviewScope.events`, `ReviewScope.periodNamed` and `ReviewScope.language`; routing model in `J/llm/OpenRouterClient.java`
- [ ] T023 [US3] Write `P/review-pairs/v1/` and implement `J/orchestrator/FindingPairs.java` (R10) with the rules of data-model.md for `Pair.email`, `Pair.event`, `Pair.relation` and `Pair.about`; agent model in `J/llm/OpenRouterClient.java`
- [ ] T024 [US3] Implement `J/orchestrator/ReviewText.java`: headings, days, findings, disagreements, agreements, gaps and source numbers from code
- [ ] T025 [US3] Complete `J/orchestrator/ReviewOrchestrator.java`: scope, briefs, pairs, report, sources and passages, a record for each disagreement, the ends of data-model.md, section "End of a review"; three new reasons in `J/harness/Outcome.java`
- [ ] T026 [US3] Start reviews in `J/routing/PolicyEngine.java` (both sources, budget of R7) and `J/routing/RunService.java`; add the limits of a review to `docs/03-architecture.md` and to FR-010 of spec 003; test in `T/api/ReviewTests.java` with one meeting at two times: report, evidence rows, route, limits of a review only for a review, a later "What does that email say?", an interrupted review continued through the chat
- [ ] T027 [US3] Add requests with and without a review to `evaluation/cases/route.json`, at least two of each, one in Vietnamese and one without a topic; run the routing cases once with the real model and write the result to `docs/08-test-and-evaluation-plan.md`

## Phase 6: User Story 4 - A useful result when one helper fails (Priority: P2)

**Goal**: half a review that says so. **Independent test**: the Calendar Worker runs into its limit.

- [ ] T028 [US4] Test in `T/api/ReviewTests.java` and complete `J/orchestrator/ReviewOrchestrator.java`: each worker failing for each kind of reason, both failing, findings of one worker and of both at their limit, no statement about agreement in a partial report, all findings refused

## Phase 7: User Story 5 - The owner knows what the helpers cost (Priority: P3)

**Goal**: the work of the helpers is visible and measured. **Independent test**: the lines under an answer and the table next to the prediction.

- [ ] T029 [US5] Return `workers` as in [contracts/rest-api.md](contracts/rest-api.md): `J/api/WorkerResponse.java`, `J/api/RunController.java`, `J/api/ConversationController.java`, `J/persistence/SpanRepository.java`; tests in `T/api/ReviewTests.java`: after loading again, after a continued run, empty for other paths, not for another user
- [ ] T030 [US5] Show the lines and the three new stop reasons in `frontend/lib/conversation.ts` and `frontend/components/Chat.tsx`; tests in `frontend/lib/conversation.test.ts`; describe them in `docs/07-ui-design.md` and `docs/05-api-spec.md`
- [ ] T031 [US5] Run 5 made-up reviews with the workers and with the single agent, once, with the same model and limits, in `T/live/LiveReviewTests.java` (R15); write the table to `docs/08-test-and-evaluation-plan.md` and next to the prediction in `docs/adr/0012-two-workers.md`, also when the workers are not better

## Phase 8: Polish

- [ ] T032 [P] Update the module, class and target architecture diagrams and add `docs/diagrams/duetmini-sequence-review.html` with its JSON; update `docs/03-architecture.md`, `docs/project-summary.md` and `README.md`
- [ ] T033 Compare the list of classes with `docs/class-notes`, run all backend and frontend checks, scan for private data
- [ ] T034 Hand test by [quickstart.md](quickstart.md) with the owner's account; then tick CDL-23 in `docs/backlog.md`

---

## Dependencies

- T001 to T003 come first; T002 can run next to T001 and T003.
- US1 (T004–T013) → US2 (T014–T018) → US3 (T019–T027) → US4 (T028) and US5 (T029–T031) → polish (T032–T034).
- Inside a story: tests and records first, then prompts, then the classes that use them.

## Parallel examples

- US1: T004, T005, T006 and T007 are different files.
- US2: T014 and T015. US3: T019, T020 and T021.

## Implementation strategy

1. **MVP**: T001 to T013. A checked Email Worker, although no user sees it yet.
2. CDL-22 adds the second worker. CDL-23 makes the review usable; stop after T028 when time is short, then the lines and the comparison follow.
3. No request is routed to the workers before T026, so the app stays usable after every task.
