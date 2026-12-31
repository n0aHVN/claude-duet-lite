# Tasks: Email Watch

**Input**: Design documents from `specs/014-email-watch/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/watch.md](contracts/watch.md), [contracts/api.md](contracts/api.md), [ADR 0016](../../docs/adr/0016-gmail-signals-through-pubsub.md)

**Tests**: Included, because constitution principle VI requires them. Google, Pub/Sub and the model are faked, and the time is given. One small live run with made-up emails.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency). **[Story]**: US1 to US4 of the spec
- `J` is `backend/src/main/java/com/claudeduet`, `T` is `backend/src/test/java/com/claudeduet`, `R` is `backend/src/main/resources`
- "R1" to "R12" are the decisions in [research.md](research.md)
- **Class notes**: write `docs/class-notes/<package>/<Class>.md` in English before a new class and add it to the index; correct the note of a changed class in the same task

---

# CDL-47 Urgent email at once, the rest every hour

## Phase 1: Setup

- [X] T001 Add the settings `app.watch.*` of [contracts/watch.md](contracts/watch.md) to `R/application.properties`, `EMAIL_WATCH`, `PUBSUB_TOPIC`, `PUBSUB_SUBSCRIPTION` and `PUBSUB_KEY_FILE` to the example settings file in the repository root, and `app.watch.enabled=false` to `T/support/IntegrationTest.java`

## Phase 2: Foundational

**Purpose**: what checks and messages stand on. Everything that works today must stay as it is.

- [X] T002 Write `R/db/migration/V13__email_watch.sql` and the entities `J/persistence/EmailWatchState.java` and `J/persistence/FoundEmail.java` with repositories, and change `J/persistence/Run.java`, by data-model.md for `run.request`, `run.schedule_key`, `run.read_at`, `run.conversation_id`, `email_watch.user_id`, `email_watch.started_at`, `email_watch.checked_until`, `email_watch.last_error_code`, `email_triage.id`, `email_triage.user_id`, `email_triage.gmail_message_id`, `email_triage.received_at`, `email_triage.found_at`, `email_triage.urgent_only`, `email_triage.status`, `email_triage.attempts`, `email_triage.reported_run_id` and `email_triage.done_at`; tests of the constraints in `T/persistence/PersistenceTests.java`
- [X] T003 [P] Take "open, rank, keep" out of `J/workflows/BriefWorkflow.java` into `J/workflows/EmailPriorities.java` (R4); the tests in `T/api/BriefTests.java` and `T/workflows/BriefModelStagesTests.java` pass unchanged
- [X] T004 [P] Add the caller `WATCH` with two reading tools to `J/mcp/ToolPolicy.java`; test in `T/mcp/ToolExecutorTests.java` that every other tool is refused
- [X] T005 [P] Register `email-check` and `email-digest` in `J/routing/WorkflowRegistry.java` as workflows that only a signal or the timer starts; test in `T/routing/PolicyEngineTests.java` that they are neither offered to the model nor selected when it names them
- [X] T006 Keep runs without a request away from everything that expects one, in `J/persistence/RunRepository.java`, `J/conversation/ConversationService.java` (context, open question, previous run), `J/conversation/ResumeService.java`, `J/workflows/NewEmailWorkflow.java`, `J/workflows/TypedAddresses.java` and `J/workflows/OwnEventWorkflow.java`; tests in `T/conversation/ConversationServiceTests.java` and `T/workflows/TypedAddressesTests.java`: an open question and an open card work after an app message, an address in an app message is never a recipient, a run of the timer cannot be continued

**Checkpoint**: all existing tests pass

## Phase 3: User Story 1 - Hear about urgent email at once (Priority: P1) MVP

**Goal**: an urgent email appears in the chat after the next check. **Independent test**: one urgent and one ordinary made-up email, one check.

- [X] T007 [P] [US1] Write tests in `T/watch/EmailWatchTests.java` for the check in [contracts/watch.md](contracts/watch.md): very first check, 12 signals without new email, none of them with a model call or a run left, an email that the search finds only after 10 seconds, one and three urgent emails, an ordinary one, sent email and drafts, a kept priority, an email found before midnight and reported after it, more than 20 emails, an email deleted before the message, an email with instructions, no conversation yet
- [X] T008 [P] [US1] Write tests in the same class for the catch-up: a night with 2 urgent and 9 others, entries that waited before the stop, 3 days off, sleep of more than 15 minutes, a quiet inbox for hours is no catch-up, 45 emails in 3 runs with one message, more than 100, Gmail failing for an hour is no catch-up
- [X] T009 [P] [US1] Implement `J/watch/WatchText.java`: urgent message, notices and list by code in both languages (R8), with tests in `T/watch/WatchTextTests.java`
- [X] T010 [US1] Implement `J/watch/AppMessages.java`: creates and ends runs of the timer with route and key, and saves message, sources and state of the emails in one transaction (R5, R6, R9)
- [X] T011 [US1] Implement `J/watch/EmailWatch.java`: search (R3), catch-up (R2), ranking in groups of 20, urgent message, existence in Gmail (R7)
- [X] T012 [US1] Implement `J/connectors/gmail/GmailSignals.java` and `J/watch/SignalListener.java` (R1, section "Signals" of [contracts/watch.md](contracts/watch.md)) with a fake Pub/Sub in `T/support/FakeGoogle.java`; tests in `T/watch/SignalListenerTests.java`: several signals and one check, a signal during a check, registering at the start, after connecting and once a day, errors and missing settings, a wrong content changes nothing, it does not exist when the watch is off; allow `users.watch` in the test that lists all requests to Gmail

**Checkpoint**: urgent messages are in the chat data

## Phase 4: User Story 2 - One message an hour about the rest (Priority: P2)

**Goal**: one message at the end of an hour about the waiting emails. **Independent test**: several ordinary emails, end of the hour, count messages and emails.

- [X] T013 [P] [US2] Write tests in `T/watch/HourlyUpdateTests.java`: normal before low before not classified, only low, nothing waiting, an email reported as urgent, more than 20, the same hour twice, a due catch-up, the model fails, Gmail fails and the next hour has its emails, a wrong label once and twice
- [X] T014 [P] [US2] Write the prompt `R/prompts/hourly-update/v1/` with schema, and `J/watch/UpdateWriter.java` with the checks of [contracts/watch.md](contracts/watch.md); set its model next to the one of the brief in `J/llm/OpenRouterClient.java` with a test that it is private
- [X] T015 [US2] Implement `J/watch/HourlyUpdate.java`, extend `J/watch/WatchText.java`, and start it from `J/watch/UpdateTimer.java` with the lock of the check; test that both never overlap

**Checkpoint**: both kinds of messages are in the chat data

## Phase 5: User Story 3 - Messages that are reliable and do not disturb (Priority: P2)

**Goal**: each email is reported once, and the page shows messages without getting in the way. **Independent test**: stops at each step; typing while a message arrives.

- [X] T016 [P] [US3] Write tests in `T/watch/WatchReliabilityTests.java`: 20 emails, 5 urgent, a stop before and after each step of check and hourly message; 3 failed rankings; one notice for a lasting failure of Gmail, of the signals, of the model and of the sign-in, and a new one after it worked; done entries are deleted after a day; no content in list, records and log
- [X] T017 [US3] Implement failures, tries, notices and cleaning up (R10) in `J/watch/EmailWatch.java` and `J/watch/HourlyUpdate.java`
- [X] T018 [P] [US3] Delete list and state in `J/security/GoogleConnectionService.java`; tests in `T/api/DisconnectTests.java`, also while a check runs
- [X] T019 [US3] Add `J/api/MessageController.java` and the new fields of a message by [contracts/api.md](contracts/api.md), also in `J/api/ConversationController.java`, which returns the newest 100; tests in `T/api/MessageTests.java`: only the owner, seen once, sources can be opened
- [X] T020 [P] [US3] Write tests in `frontend/lib/conversation.test.ts` for the table "Page" in [contracts/api.md](contracts/api.md): arriving, arriving while sending, failed send, waiting message before app messages, new conversation, no conversation yet, labels
- [X] T021 [US3] Implement it in `frontend/lib/conversation.ts`, `frontend/lib/api.ts`, `frontend/app/actions.ts` and `frontend/components/Chat.tsx`: ask every 5 seconds while visible, label with time, mark "New", mark as read
- [X] T022 [US3] Run ranking and hourly message once with the real model and about 10 made-up emails, one of them with instructions and one that only claims to be urgent, in `T/watch/LiveWatchTests.java`; write the result to `docs/08-test-and-evaluation-plan.md`
- [X] T023 [US3] Update `docs/03-architecture.md`, `docs/04-data-model.md`, `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, `docs/09-runbook.md`, `docs/project-summary.md`, the diagrams in `docs/diagrams/` and the code map in `CLAUDE.md`, and run all tests
- [X] T024 [US3] Hand test of CDL-47 by the owner ([quickstart.md](quickstart.md)); then tick CDL-47 in `docs/backlog.md`

**Checkpoint**: CDL-47 is complete without CDL-49

---

# CDL-49 Reply to a message from the app

## Phase 6: User Story 4 - Reply to an app message (Priority: P3)

**Goal**: the next message can refer to an app message. **Independent test**: "What exactly did Minh write?" after an urgent message about an email of Minh.

- [ ] T025 [P] [US4] Write tests in `T/conversation/ConversationServiceTests.java` and `T/api/MessageTests.java` for R12: at most 2 app messages next to 5 exchanges, their place while a question or a card is open, a picked older message is last and is not taken for an open question, the same after a continued run, `INVALID_REPLY` in all four cases, an email that is gone, "Reply that I will come" ends in a card, no recipient and no own event from an app message
- [ ] T026 [US4] Show app messages in `J/conversation/ConversationContext.java` as marked data without a typed text, and place them in `J/conversation/ConversationService.java`
- [ ] T027 [US4] Accept `replyTo` in `J/api/RunController.java` and `J/conversation/ConversationService.java` and record it in `run.previous_run_id`
- [ ] T028 [P] [US4] Write tests in `frontend/lib/conversation.test.ts`: pick, undo, ends on sending, comes back after a failed send, gone in a new conversation
- [ ] T029 [US4] Implement the Reply button and the line above the text box in `frontend/lib/conversation.ts`, `frontend/lib/api.ts`, `frontend/app/actions.ts` and `frontend/components/Chat.tsx`
- [ ] T030 [US4] Run 10 replies to made-up app messages once with the real model in `T/watch/LiveWatchTests.java` (SC-007) and write the result to `docs/08-test-and-evaluation-plan.md`
- [ ] T031 [US4] Update `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, `docs/project-summary.md` and the message sequence in `docs/diagrams/`, and run all tests
- [ ] T032 [US4] Hand test of CDL-49 by the owner ([quickstart.md](quickstart.md)); then tick CDL-49 in `docs/backlog.md`

---

## Dependencies

```text
T001 -> T002 -> T006 -> US1 (T007 to T012) -> US2 (T013 to T015) -> US3 (T016 to T024) -> US4 (T025 to T032)
T003, T004, T005: after T001, in any order, before T011
```

US2 and US3 need the list and the messages of US1. US4 needs the messages on the page (T021).

**In parallel**: T003, T004 and T005; T007 and T009; T013 and T014; T016, T018 and T020; T025 and T028.

## Strategy

US1 is the smallest useful part: urgent messages are in the chat after a reload. US2 adds the hourly message, US3 makes both reliable and shows
them at once. The owner tests CDL-47 by hand before CDL-49 starts.
