# Tasks: Send a Reply or a New Email after Approval

**Input**: Design documents from `specs/005-approval-send-reply/`

**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/](contracts/), [ADR 0013](../../docs/adr/0013-send-a-reply-after-approval.md), [ADR 0014](../../docs/adr/0014-send-a-new-email-to-a-typed-address.md)

**Tests**: Included, because constitution principle VI requires them. Google and the model are faked. Only T025, T028, T034 and T036 use real services.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no unfinished dependency). **[Story]**: US1 to US5 of the spec
- `J` is `backend/src/main/java/com/claudeduet`, `T` is `backend/src/test/java/com/claudeduet`, `P` is `backend/src/main/resources/prompts`
- "R1" to "R13" are the decisions in [research.md](research.md)
- **Class notes**: write `docs/class-notes/<package>/<Class>.md` in English before a new class and add it to the index; correct the note of a changed class in the same task

---

# CDL-55 Send a reply after approval

## Phase 1: Setup

No setup: no new dependency.

## Phase 2: Foundational

**Purpose**: a card can be saved and read. Nothing can be sent.

- [X] T001 Create `backend/src/main/resources/db/migration/V9__approval.sql`, the entities `J/persistence/Approval.java` and `J/persistence/OutgoingEmail.java` and their repositories, by data-model.md: `approval.id`, `approval.run_id`, `approval.user_id`, `approval.action`, `approval.fingerprint`, `approval.state`, `approval.created_at`, `approval.expires_at`, `approval.decided_at`, `outgoing_email.approval_id`, `outgoing_email.reply_to_message_id`, `outgoing_email.thread_id`, `outgoing_email.recipient`, `outgoing_email.recipient_name`, `outgoing_email.subject`, `outgoing_email.encrypted_text`, `outgoing_email.gmail_message_id` and `outgoing_email.sent_at`; each change of state is one update with the expected state in its condition; tests in `T/persistence/PersistenceTests.java`
- [X] T002 [P] Implement `J/approval/Fingerprint.java` (R4); tests in `T/approval/FingerprintTests.java`: each single changed part gives another value, and moving a character from one part to the next does too
- [X] T003 Implement `J/approval/Card.java` and, in `J/approval/ApprovalService.java`, saving a card with an encrypted text, replacing an older waiting card of the conversation, and reading a card of its owner; setting `app.approval.valid-for` (15 minutes) in `application.properties`; let `J/persistence/Run.java` end again with the result of a decision (R10); record each change of state without content in `J/observability/AuditTrail.java`; tests in `T/approval/ApprovalServiceTests.java`

**Checkpoint**: all existing tests pass

## Phase 3: User Story 1 - A reply is written and shown, not sent (Priority: P1) MVP

**Goal**: a request for a reply gives a card. **Independent test**: ask for a reply to a made-up email; the card shows its sender and the full text, and the fake mailbox got no write.

- [X] T004 [P] [US1] Write tests in `T/workflows/ReplyWorkflowTests.java` for [contracts/reply-writing.md](contracts/reply-writing.md): an email named in the conversation, one, several and no search results, own email, sender without a usable address, no-reply warning, another reply address ignored, each action of the model, a wrong form once and twice, an email with an instruction, the current text as input of a change, a new card replaces the old one
- [X] T005 [P] [US1] Move the search part of `J/harness/DirectLookup.java` to `J/harness/SearchValues.java` (R2) without a change of behaviour; the existing lookup tests stay as they are
- [X] T006 [P] [US1] Write `P/reply-writing/v1/` (system, user, schema) and put it on the routing model in `J/llm/OpenRouterClient.java`; test in `T/llm/ModelSettingsTests.java`
- [X] T007 [US1] Implement `J/workflows/ReplyWriter.java` (R3): one call, checks of action and text, one correction
- [X] T008 [US1] Implement stages 2 to 5 in `J/workflows/ReplyWorkflow.java`, with the new stop reasons in `J/harness/Outcome.java`; recipient, name and subject come from the opened email only
- [X] T009 [US1] Add the intents `EMAIL_REPLY` and `NEW_EMAIL`, the kind of the waiting card as input, and the workflow `email-reply`; until T032 a new email is answered with "not available yet": `P/request-analysis/v5/`, `J/routing/RequestAnalysis.java`, `J/routing/RequestAnalyzer.java`, `J/routing/WorkflowRegistry.java`, `J/routing/PolicyEngine.java` and `J/routing/RunService.java` (also its text about what the app never does); tests in `T/routing/PolicyEngineTests.java` and `T/routing/RequestAnalyzerTests.java`: a reply to a known email, an unclear request, forwarding and deletion still declined, a new email needs no source, "yes, send it" reaches the workflow
- [X] T010 [US1] Return `card` by [contracts/rest-api.md](contracts/rest-api.md) from `J/api/RunController.java` and `J/api/ConversationController.java` with `J/api/CardResponse.java`; tests in `T/api/ApprovalTests.java`: the card is there after loading the conversation again, and another task leaves it unchanged
- [X] T011 [US1] Show the card with recipient, subject, answered email, warning, time limit and an editable text with a counter in `frontend/components/EmailCard.tsx`, with its rules and texts in `frontend/lib/card.ts` and `frontend/lib/card.test.ts`; use it in `frontend/components/Chat.tsx`, `frontend/lib/api.ts` and `frontend/lib/conversation.ts`; the text is rendered as text, never as HTML

**Checkpoint**: cards appear, without buttons; the app still cannot send

## Phase 4: User Story 2 - The approved reply is sent once (Priority: P1)

**Goal**: one press sends exactly the shown content one time. **Independent test**: approve with a fake mailbox, press twice, and stop at each step; one email at most.

- [X] T012 [P] [US2] Write tests in `T/connectors/gmail/OutgoingMessageTests.java`: headers of R7, Vietnamese text and subject, line breaks in a header value refused, an address with a name, two addresses or non-ASCII refused
- [X] T013 [P] [US2] Write tests in `T/approval/EmailSenderTests.java` for [contracts/tools.md](contracts/tools.md): each of the five checks sends nothing when it fails, an approval that is too old at the moment of sending, a double press, two texts at the same time, a stop before and after the request, a timeout with the mark found and not found, a clear refusal, never a second request
- [X] T014 [US2] Implement `J/connectors/gmail/OutgoingMessage.java`, a `sendOnce` without a retry in `J/connectors/GoogleCalls.java`, and sending with the second check of the sender and the search for the mark (R6, R7) in `J/connectors/gmail/GmailConnector.java`; let `T/support/FakeGoogle.java` accept a sending
- [X] T015 [US2] Add the caller `APPROVAL` and limit `APP` to the three reads in `J/mcp/ToolPolicy.java`, the tools `gmail_send_reply` and `gmail_find_sent` in `J/mcp/ToolDefinitions.java` and `J/mcp/McpServerConfig.java`, and `callApproved` in `J/mcp/ToolExecutor.java` (R8); tests in `T/mcp/ToolExecutorTests.java` and `T/harness/AgentToolsTests.java`: every other caller is refused and no model is shown the tools; `T/security/ReadOnlyTests.java` allows `messages.send` in one place and nothing else new
- [X] T016 [US2] Implement approving in `J/approval/ApprovalService.java` (check the length, save the shown text with a new fingerprint, `WAITING` to `SENDING` in one transaction) and `J/approval/EmailSender.java` (R5, R6), also the check of a card that is still `SENDING` after 60 seconds
- [X] T017 [US2] Add `POST /api/approvals/{id}/approve` in `J/api/ApprovalController.java`; tests in `T/api/ApprovalTests.java`: CSRF, invalid text keeps the card open, a card of another user gives 404, a subject sent for a reply is refused, an edited text is the one that is sent
- [X] T018 [US2] Add the button **Approve and send** with a busy state and the results sent, not sent and not known in `frontend/components/EmailCard.tsx`, `frontend/lib/card.ts`, `frontend/lib/api.ts` and `frontend/app/actions.ts`; tests in `frontend/lib/card.test.ts`

**Checkpoint**: a reply can be sent in tests; without the new permission of Google a real one is refused

## Phase 5: User Story 3 - Denied, expired or changed means not sent (Priority: P1)

**Goal**: "no" and "too late" always work. **Independent test**: deny, let expire, use another user and a changed content; nothing is sent and each case is recorded.

- [X] T019 [US3] Write tests in `T/approval/ApprovalServiceTests.java` and `T/api/ApprovalTests.java`: denied, expired, replaced and cancelled cards cannot be approved, deny and approve at the same time, a changed row in the database, the state after a restart, the record of each case without content
- [X] T020 [US3] Implement deny and expiry by time in `J/approval/ApprovalService.java`, and `POST /api/approvals/{id}/deny` in `J/api/ApprovalController.java`
- [X] T021 [US3] Add the button **Deny** and the results denied, expired, replaced and cancelled in `frontend/components/EmailCard.tsx`, `frontend/lib/card.ts`, `frontend/lib/api.ts` and `frontend/app/actions.ts`; tests in `frontend/lib/card.test.ts`

**Checkpoint**: all states of a card work

## Phase 6: User Story 4 - Permission to send is asked for clearly (Priority: P2)

**Goal**: sending is allowed separately, reading works without it. **Independent test**: a connection without the permission answers questions, and a reply request says what to do.

- [X] T022 [US4] Ask for `gmail.send` at sign-in, tell whether it was granted, ask for consent again while it is missing, and on disconnect delete the content of cards and cancel a waiting one, in `J/security/SecurityConfig.java` and `J/security/GoogleConnectionService.java` (R9); field `sending` in `J/api/ConnectionController.java`; tests in `T/api/DisconnectTests.java`, the existing connection tests and `T/security/ReadOnlyTests.java`, which allows `gmail.send` as the only new permission
- [X] T023 [US4] Add stage 1 of the workflow in `J/workflows/ReplyWorkflow.java`; test in `T/workflows/ReplyWorkflowTests.java` that no email is read and no model is called without the permission
- [X] T024 [US4] Show whether sending is allowed and how to allow it in `frontend/components/ConnectionCard.tsx` and `frontend/lib/api.ts`

## Phase 7: Polish

- [X] T025 [P] Add requests for a reply in `evaluation/cases/route.json`; `route-send-email` ("Reply to Minh that I agree with the offer") now expects the workflow `email-reply`, because the owner changed the rule on 29/12 (constitution 4.0.0), and its note says so; run the labelled cases once with v4 and v5, and 8 made-up reply requests once in `T/workflows/LiveEmailTests.java`; write the numbers to `docs/08-test-and-evaluation-plan.md`
- [X] T026 [P] Update `docs/03-architecture.md`, `docs/04-data-model.md`, `docs/05-api-spec.md`, `docs/06-security.md` (also the remaining risk), `docs/07-ui-design.md`, `docs/09-runbook.md` (connect again, permission in Google Cloud), `docs/mcp.md`, `docs/project-brief.md`, the diagrams in `docs/diagrams/`, the rule about sending in `.claude/skills/backend-dev/SKILL.md` and the code map in `CLAUDE.md`
- [X] T027 Run all backend and frontend tests, compare the classes with their notes, and tick the verified criteria of CDL-55 in `docs/backlog.md`
- [X] T028 Hand test with the user by [quickstart.md](quickstart.md), only with an email from the user's own second address; check first that Gmail keeps our mark (R6), and note the time until the card and until the result (SC-004: 30 s and 10 s)

---

# CDL-56 Send a new email after approval

## Phase 8: User Story 5 - A new email to an address that the user typed (Priority: P2)

**Goal**: the same card for an address that the user typed, with nothing from the mailbox in the text. **Independent test**: a fake mailbox with an instruction and another address; the card shows the typed address, the prompt holds no word of the mailbox, and one email leaves after Approve.

- [ ] T029 [P] [US5] Write tests in `T/workflows/TypedAddressesTests.java` for each rule of R12: one, two and no address in the request, the answer to a question, an earlier address by its name, by the message that names the person and with Vietnamese accents, two that fit, another conversation, a waiting card, an address that stands only in an answer of the app or an email, incomplete and non-ASCII addresses
- [ ] T030 [P] [US5] Write tests in `T/workflows/NewEmailWorkflowTests.java` for [contracts/email-writing.md](contracts/email-writing.md): each action, a name that the user did not write, a wrong form once and twice, a change of a waiting card, no permission, and a marked text in emails, events and answers of the app that never reaches the prompt
- [ ] T031 [US5] Implement `J/workflows/TypedAddresses.java` (R12) on the messages of the conversation in `J/persistence/RunRepository.java`
- [ ] T032 [US5] Write `P/email-writing/v1/` (system, user, schema) and put it on the routing model in `J/llm/OpenRouterClient.java`; implement `J/workflows/NewEmailWriter.java` and `J/workflows/NewEmailWorkflow.java` (R11) without access to emails, events or known items; let `J/routing/WorkflowRegistry.java`, `J/routing/PolicyEngine.java` and `J/routing/RunService.java` start it; tests in `T/routing/PolicyEngineTests.java`
- [ ] T033 [US5] Send a new email: `gmail_send_new` in `J/mcp/ToolPolicy.java`, `J/mcp/ToolDefinitions.java` and `J/mcp/McpServerConfig.java`, a message without a thread in `J/connectors/gmail/OutgoingMessage.java` and `J/connectors/gmail/GmailConnector.java`, the edited subject (R13) and the second check of the address in `J/approval/ApprovalService.java`, `J/approval/EmailSender.java` and `J/api/ApprovalController.java`; tests in `T/approval/EmailSenderTests.java`, `T/mcp/ToolExecutorTests.java` and `T/api/ApprovalTests.java`: each refusal of [contracts/rest-api.md](contracts/rest-api.md), the agent and the workers cannot reach the tool, double press and restart as for a reply; `T/security/ReadOnlyTests.java` stays as it is
- [ ] T034 [US5] Show a new email in `frontend/components/EmailCard.tsx`, `frontend/lib/card.ts`, `frontend/lib/api.ts` and `frontend/app/actions.ts`: "A new email will be sent to this address with this content", an editable subject with its limit, no answered email; tests in `frontend/lib/card.test.ts`; add requests for a new email to `evaluation/cases/route.json` and run 6 made-up ones once in `T/workflows/LiveEmailTests.java`, with the numbers in `docs/08-test-and-evaluation-plan.md`

## Phase 9: Polish

- [ ] T035 Update `docs/03-architecture.md`, `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, `docs/mcp.md`, the diagrams and the code map in `CLAUDE.md`; run all backend and frontend tests, compare the classes with their notes, and tick the verified criteria of CDL-56 in `docs/backlog.md`
- [ ] T036 Hand test with the user by steps 9 to 11 of [quickstart.md](quickstart.md), only to an address of the user

---

## Dependencies

- T001 → T003; T002 can run next to T001. T003 needs both.
- US1 (T004–T011) → US2 (T012–T018) → US3 (T019–T021). US4 (T022–T024) needs only US1.
- T028 needs T001 to T027. A real email cannot leave before T022.
- CDL-56 (T029–T036) starts after T028. T029 → T031, T030 → T032; T033 needs T031 and T032, T034 needs T033.
- Inside a story: tests first, then the classes, then the endpoint, then the page.

## Parallel examples

- Foundational: T001 and T002. US1: T004, T005 and T006. US2: T012 and T013. Polish: T025 and T026. US5: T029 and T030.
- US3 and US4 change different classes, except `ReplyWorkflow` and the API client of the page.

## Implementation strategy

1. **MVP**: T001 to T011. The user can ask for a reply and read it on a card.
2. US2 and US3 belong together before anybody uses the feature: a card that can be approved must also be deniable and expire.
3. US4 makes real sending possible, so it comes last in CDL-55, after every refusal is tested.
4. CDL-56 adds a second kind of card to a path that was already tried by hand.
