# Tasks: Simple chat page

**Input**: Design documents from `specs/011-simple-chat/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/chat-page.md, quickstart.md

**Tests**: included; the constitution asks for tests of success and failure paths

**Ticket**: CDL-42

## Phase 1: Setup

- [X] T001 Add the script `test` (`node --test`) to `frontend/package.json` and allow `.ts` endings in imports in `frontend/tsconfig.json`, per research.md R5

## Phase 2: Foundational

- [X] T002 Add `startRun` with its time limit and problem codes to `frontend/lib/api.ts`, per research.md R3 and contracts/chat-page.md

## Phase 3: User Story 1 - Send a request and read the reply (P1) 🎯 MVP

**Goal**: a signed-in user sends a request and reads the reply with path and reason

**Independent Test**: sign in, open `/chat`, send "Prepare my daily brief", read reply, path and reason

- [X] T003 [US1] Write tests for sending, order of messages, limits and path texts in `frontend/lib/conversation.test.ts`
- [X] T004 [US1] Implement the conversation rules in `frontend/lib/conversation.ts`, per data-model.md `Conversation.messages`, `Conversation.draft` and `Conversation.sending`
- [X] T005 [US1] Add `sendRequestAction`, which checks its input again and never throws, to `frontend/app/actions.ts`, per research.md R2
- [X] T006 [US1] Build the conversation and request box in `frontend/components/Chat.tsx`, plain text only, per research.md R6
- [X] T007 [US1] Build the page for signed in, signed out and unreachable in `frontend/app/chat/page.tsx`, and link to it from `frontend/components/ConnectionCard.tsx`

**Checkpoint**: a request can be sent and its reply read

## Phase 4: User Story 2 - Answer a question from the app (P2)

**Goal**: the next message counts as the answer to an open question

**Independent Test**: get a question, answer it, and see that the answer was linked to it

- [X] T008 [US2] Add tests for answering, leaving and keeping an open question in `frontend/lib/conversation.test.ts`
- [X] T009 [US2] Implement data-model.md `Conversation.openQuestionId` in `frontend/lib/conversation.ts`, with the hint and **Ask something else** in `frontend/components/Chat.tsx`

**Checkpoint**: questions and answers are linked

## Phase 5: User Story 3 - Understand what is happening (P2)

**Goal**: every state and problem is told apart

**Independent Test**: cause each state and each problem once and compare the texts

- [X] T010 [US3] Add tests for every label and problem of contracts/chat-page.md in `frontend/lib/conversation.test.ts`
- [X] T011 [US3] Implement labels and problems in `frontend/lib/conversation.ts`, and the working state, too long hint and announcements in `frontend/components/Chat.tsx`

**Checkpoint**: all stories work

## Phase 6: Polish

- [X] T012 Check every row of quickstart.md that needs no real model in a browser with a stand-in backend, and record the result in `docs/08-test-and-evaluation-plan.md`
- [X] T013 Update `docs/07-ui-design.md`, `docs/09-runbook.md`, `docs/project-summary.md` and `.claude/skills/frontend-dev/SKILL.md` (test command)
- [X] T014 Tick the CDL-42 criteria in `docs/backlog.md` and update the ticket in Jira

## Dependencies

- T001 and T002 first; then T003 to T007 in order. T008 to T011 build on User Story 1 and share its files, so they run in order.
- T012 needs all stories. T014 is last.

## Parallel Example

T001 and T002 change different files and can run together. The other tasks share files.

## Implementation Strategy

User Story 1 alone is a usable page. User Stories 2 and 3 follow in the same ticket, because CDL-42 needs them.
