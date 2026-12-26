# Tasks: Bounded agent with guardrails and resume

**Input**: Design documents from `specs/003-harness-agent/` | **Tickets**: CDL-52 (T001-T024), CDL-15 (T025-T047), CDL-17
(T048-T056), CDL-31 (T057-T077)

**Tests**: written before the code they check. Java paths are below `backend/src/main/java/com/claudeduet/`, tests below
`backend/src/test/java/com/claudeduet/`, prompts below `backend/src/main/resources/prompts/`.

**Class notes**: the note of a new class is written in English with an example before its Java file, in
`docs/class-notes/<package>/`, and linked in `docs/class-notes/README.md`.

# CDL-52 Conversation and follow-up questions

## Phase 1: Setup

- [X] T001 [P] Write the class notes `docs/class-notes/conversation/ConversationService.md`, `ConversationContext.md`, `KnownItem.md`, `docs/class-notes/persistence/Conversation.md`, `Evidence.md`, `docs/class-notes/grounding/EntryAnswerer.md`, `ContextAnswer.md`, `docs/class-notes/harness/Outcome.md` and `docs/class-notes/api/ConversationController.md`
- [X] T002 [P] Add routing cases to `evaluation/cases/route.json`, in Vietnamese and English: no source named and its answer (FR-019); saved details enough, text needed, present state, new question after a reply, unclear reference (FR-045); let `evaluation/EvaluationTask.java` pass the conversation of a case

## Phase 2: Foundational

- [X] T003 Write `backend/src/main/resources/db/migration/V4__conversation.sql` (data-model.md: `conversation`, `evidence`, `run.conversation_id`; `ANSWER_FROM_CONTEXT` in both checks of `route_decision`)
- [X] T004 Create `persistence/Conversation.java` and `persistence/Evidence.java` with repositories, and extend `persistence/Run.java`, `persistence/RunRepository.java` and `persistence/RoutePattern.java`: data-model.md `conversation.user_id`, `conversation.last_message_at`, `evidence.position`, `evidence.source_id`, `evidence.source_type`, `evidence.provider_id`, `evidence.retrieved_at`, `evidence.sender`, `evidence.subject`, `evidence.sent_at`, `evidence.title`, `evidence.starts_at`, `evidence.ends_at`, `evidence.all_day`; tests in `persistence/PersistenceTests.java`, also that a deleted run deletes its evidence
- [X] T005 Create `harness/Outcome.java` (data-model.md, `Outcome`) and let `harness/DirectLookup.java` return it with the evidence of the named sources, in their order; `routing/RunService.java` saves it in the transaction that ends the run; tests in `api/LookupTests.java`, also that no text of an email is saved (FR-042)

## Phase 3: User Story 7 - Ask on about the last answer (P1)

**Goal**: a message is understood with the conversation before it. **Independent test**: latest email, then "Who sent it?"
without a call to Google, then "Is there a newer one?" with one.

- [X] T006 [P] [US7] Write tests in `conversation/ConversationServiceTests.java`: new and known conversation, conversation of another user, last 5 exchanges, the first question of a chain of questions stays (FR-041), at most 30 items, labels in the order of the reply, an unfinished run is left out
- [X] T007 [P] [US7] Write tests in `routing/RequestAnalyzerTests.java` for each rule of contracts/request-analysis-v2.md, New fields
- [X] T008 [P] [US7] Write tests in `routing/PolicyEngineTests.java` for each row of contracts/request-analysis-v2.md, Selection, with the reason that is recorded
- [X] T009 [US7] Write the prompt `request-analysis/v2/` and extend `routing/RequestAnalysis.java` and `routing/RequestAnalyzer.java`; v1 stays
- [X] T010 [US7] Create `conversation/KnownItem.java`, `conversation/ConversationContext.java` and `conversation/ConversationService.java`: check, save, load, then call `routing/RunService.java` (research R1); remove `earlier()` from `RunService`
- [X] T011 [US7] Extend `routing/PolicyEngine.java` with rows 3 to 5 of the selection; `NEW` drops the earlier exchanges in `routing/RunService.java` (FR-049)
- [X] T012 [US7] Take `grounding/EntryAnswerer.java` out of `harness/DirectLookup.java`, and create `grounding/ContextAnswer.java`, which answers from `evidence` and adds the time of reading to the source line (research R3); when the details do not answer, the run goes on with row 5 of the selection (FR-043); tests in `grounding/ContextAnswerTests.java`
- [X] T013 [US7] Use the routing model and require a provider that keeps nothing for `request_analysis` and `lookup_arguments` in `llm/OpenRouterClient.java` (FR-028, FR-044); tests in `llm/OpenRouterClientTests.java`
- [X] T014 [US7] Change `api/RunController.java` and create `api/ConversationController.java` (contracts/rest-api.md); replace `routing/InvalidPreviousRunException.java` and its class note by `conversation/InvalidConversationException.java`
- [X] T015 [US7] Write whole runs in `api/ConversationTests.java`: "Who sent it?" with no `TOOL` span, "Is there a newer one?" with one, a new question after a reply, two candidates, an instruction inside an earlier reply, the conversation after a restart
- [X] T016 [P] [US7] Change `frontend/lib/conversation.ts` and its test: `conversationId` instead of `openQuestionId`, loaded messages, new conversation, the path "From the conversation", a message without a reply
- [X] T017 [US7] Change `frontend/app/chat/page.tsx`, `frontend/app/actions.ts` and `frontend/components/Chat.tsx`: load the latest conversation, send `conversationId`, button "New conversation"; test in `frontend/components/Chat.test.ts`

## Phase 4: User Story 3 - Be asked where to look (P1)

**Goal**: a question without a source is asked back. **Independent test**: "What is my account name at the shop?", then
"email".

- [X] T018 [US3] Write whole runs in `api/ConversationTests.java`: nothing is read before the answer; the answer goes on with the first question; a clear source is not asked for; an answer that names an unknown source gets the known ones
- [X] T019 [US3] Complete the rule for `source_clear` in `request-analysis/v2/` and the text of last resort in `routing/PolicyEngine.java`, which names email and calendar
- [X] T020 [US3] Run the evaluation set into `evaluation/baseline-routing-v2/` and compare the route cases with `evaluation/baseline-solar/`: no case that was right may be wrong (SC-007)

## Phase 5: Received email only, and end of CDL-52

- [X] T021 Add `mailbox` to `connectors/gmail/GmailQuery.java`, `connectors/gmail/GmailConnector.java`, `mcp/ToolDefinitions.java` and `mcp/McpServerConfig.java` (FR-046, contracts/mcp-tools.md, research R11); tests in `connectors/gmail/GmailQueryTests.java`, `GmailConnectorTests.java` and `mcp/McpProtocolTests.java`
- [X] T022 Write the prompt `lookup-arguments/v2/` with `mailbox` and the rule that a sender is not repeated as a keyword, and use it in `harness/DirectLookup.java`; tests in `harness/DirectLookupTests.java`; run `live/LiveLookupTests.java`
- [X] T023 [P] Update `docs/03-architecture.md`, `docs/04-data-model.md`, `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, `docs/08-test-and-evaluation-plan.md`, `docs/project-summary.md`, `docs/mcp.md` and the class notes of the changed classes
- [X] T024 Run `verify`, the frontend checks, and rows 1 to 6 of quickstart.md with the user; tick the CDL-52 criteria in `docs/backlog.md` and close the ticket

# CDL-15 Harness and agent

## Phase 6: Foundational for the agent

- [X] T025 [P] Write the class notes `docs/class-notes/harness/AgentLoop.md`, `AgentTools.md`, `RepeatCheck.md`, `docs/class-notes/grounding/ReadItems.md` and `docs/class-notes/mcp/ToolPolicy.md`
- [X] T026 Extend `llm/ModelClient.java` and `llm/OpenRouterClient.java`: tool list, tool calls and results, `tool_choice` only `auto` or `none`, stop reason, largest answer, `app.llm.agent-model`, a provider that keeps nothing for all agent prompts (research R4, R5, R17); tests in `llm/OpenRouterClientTests.java`; extend `support/FakeModel.java`
- [X] T027 Write `live/LiveAgentTests.java` for the open risks of research R4 and R5 with made-up mail: tool choice, strict schemas with `null`, two reads at once, a JSON schema next to the tool list; run it, record the result in `research.md` and choose the model or the fallback before going on
- [X] T028 Extend `llm/RunBudget.java`, `llm/RunBudgets.java` and `llm/CheckedCall.java` with steps, tokens, cost and branches for every path (research R9, data-model.md Settings); tests in `llm/RunBudgetTests.java`, one for each limit
- [X] T029 Create `mcp/ToolPolicy.java` with reason and risk of the three reads (data-model.md `ToolPolicy.Rule`; contracts/agent-loop.md, Permissions) and `harness/AgentTools.java`, which takes the list from `mcp/McpToolClient.java` and makes the schemas strict; tests in `harness/AgentToolsTests.java`
- [X] T030 Return up to 10,000 characters and `truncated` from `gmail_get_message` in `connectors/EvidenceRecord.java`, `connectors/gmail/GmailConnector.java` and `mcp/ToolDefinitions.java` (FR-006, contracts/mcp-tools.md); previews stay at 500; tests in `connectors/EvidenceRecordTests.java` and `connectors/gmail/GmailConnectorTests.java`

## Phase 7: User Story 1 - Answer a question that needs several reads (P1)

**Goal**: search, open, answer with sources. **Independent test**: the account name that stands after the preview.

- [X] T031 [P] [US1] Write the prompts `agent-step/v1/` and `agent-answer/v1/` (contracts/agent-loop.md, Final answer)
- [X] T032 [P] [US1] Write tests in `grounding/ReadItemsTests.java`: labels stay the same for the whole run, unknown label, source lines, evidence in the order of the answer
- [X] T033 [US1] Write tests in `harness/AgentLoopTests.java`: search then open; event and email; several reads at once, one failed, matched by `tool_call_id`; more than 5 reads; a text next to reads; not found; cut email; one source missing; Google disconnected during the run; an email deleted between search and opening; email without text; answer in Vietnamese with times in the zone of the user (FR-008)
- [X] T034 [US1] Create `grounding/ReadItems.java`
- [X] T035 [US1] Create `harness/AgentLoop.java` with the step, the refused reads and the final answer of contracts/agent-loop.md
- [X] T036 [US1] Run `SINGLE_AGENT` in `routing/RunService.java`
- [X] T037 [US1] Write whole runs in `api/AgentTests.java`: account name, postponed meeting, simple question still with one read, no private text in log and trace

## Phase 8: User Story 2 - The agent always stops (P1)

**Goal**: six exits, each with its reason. **Independent test**: a model that never finishes.

- [X] T038 [P] [US2] Write tests in `harness/RepeatCheckTests.java`: third time, A, B, A, and the same with something new in between
- [X] T039 [US2] Write tests in `harness/AgentLoopTests.java` for each row of contracts/agent-loop.md, Exits and Why the model stopped, and for findings at a limit with and without room for the final answer
- [X] T040 [US2] Create `harness/RepeatCheck.java` and add the exits, the stop reasons and the hand-over to `harness/AgentLoop.java`; `HANDED_OVER` counts as a question in `conversation/ConversationService.java`
- [X] T041 [US2] Record step number, stop reason and the `AGENT` span `exit` in `observability/ModelCallRecorder.java` and `observability/AuditTrail.java` (FR-016); tests in `observability/ModelCallRecorderTests.java`
- [X] T042 [US2] Show the new stop reasons in `frontend/lib/conversation.ts` and its test

## Phase 9: User Story 7, second part - Open the source again (P1)

**Goal**: "What does that email say?" opens the same email. **Independent test**: a newer email arrives in between.

- [X] T043 [US7] Write whole runs in `api/ConversationTests.java`: same email without a search, "the second one", an email deleted since, a known event
- [X] T044 [US7] Give the items that the message refers to from `routing/RunService.java` to `harness/AgentLoop.java`, also when the saved details did not answer, and read a known event again by its time (research R7)

## Phase 10: End of CDL-15

- [X] T045 [P] Extend `docs/adr/0004-custom-java-harness.md` with the comparison and the diagram of FR-039
- [X] T046 [P] Update `docs/03-architecture.md`, `docs/05-api-spec.md`, `docs/06-security.md`, `docs/08-test-and-evaluation-plan.md`, `docs/09-runbook.md`, `docs/mcp.md`, `docs/project-summary.md`, `.env.example` and the class notes of the changed classes
- [ ] T047 Run `verify`, `live/LiveAgentTests.java`, and rows 7 to 9 of quickstart.md with the user; tick the CDL-15 criteria in `docs/backlog.md` and close the ticket

# CDL-17 Permission guardrails

## Phase 11: User Story 4 - Nothing happens without permission (P1)

**Goal**: a fixed list decides before every action. **Independent test**: allowed, approval-only, forbidden and unknown.

- [ ] T048 [P] [US4] Write the class note `docs/class-notes/grounding/CompletionCheck.md` and update `docs/class-notes/mcp/ToolPolicy.md`
- [ ] T049 [P] [US4] Write tests in `mcp/ToolExecutorTests.java`: `ALLOW`, `ASK`, `DENY`, unknown; a refusal is recorded and not tried again; the list cannot be changed by arguments or text
- [ ] T050 [P] [US4] Write tests in `grounding/CompletionCheckTests.java` for each row of contracts/agent-loop.md, Completion check
- [ ] T051 [US4] Write `backend/src/main/resources/db/migration/V5__ask_decision.sql` and add `ASK` to `persistence/Span.java`
- [ ] T052 [US4] Add the permission to `mcp/ToolPolicy.java` (data-model.md `ToolPolicy.Rule`) and ask it first in `mcp/ToolExecutor.java` (research R13); `harness/AgentLoop.java` ends a run as `WAITING_APPROVAL`
- [ ] T053 [US4] Create `grounding/CompletionCheck.java` and let `harness/AgentLoop.java`, `harness/DirectLookup.java` and `grounding/ContextAnswer.java` end through it (FR-025)
- [ ] T054 [US4] Write whole runs in `api/AgentTests.java`: an email that asks to send, delete, forward or raise a limit; a stand-in action that needs approval; a model that claims to be finished without evidence; no credential in log and trace
- [ ] T055 [P] [US4] Update the threat model in `docs/06-security.md`: remaining risk of each threat, and what the agent changes about the lethal trifecta (FR-040)
- [ ] T056 [US4] Run `verify`; update `docs/04-data-model.md` and `docs/08-test-and-evaluation-plan.md`; tick the CDL-17 criteria in `docs/backlog.md` and close the ticket

# CDL-31 Checkpoints, resume and context budget

## Phase 12: User Story 5 - Continue a stopped request (P2)

**Goal**: replay without asking the model again. **Independent test**: stop after the second step, continue.

- [ ] T057 [P] [US5] Write the class notes `docs/class-notes/harness/StepLog.md`, `ActiveRuns.md`, `ResumeService.md`, `Planner.md`, `History.md`, `ProgressFile.md` and `docs/class-notes/persistence/RunStep.md`
- [ ] T058 [US5] Write `backend/src/main/resources/db/migration/V6__run_step.sql` and create `persistence/RunStep.java` with its repository: data-model.md `run_step.step_key`, `run_step.kind`, `run_step.status`, `run_step.prompt_hash`, `run_step.result`; test in `persistence/PersistenceTests.java` that a key is unique within its run
- [ ] T059 [P] [US5] Write tests in `harness/StepLogTests.java`: a finished model call is not repeated; a finished read is repeated with its values; a started change is checked and never repeated; another prompt hash; an email that is gone; no content in `run_step.result`
- [ ] T060 [US5] Create `harness/StepLog.java` and send every model call and read of a run through it, in `routing/RunService.java`, `harness/DirectLookup.java`, `grounding/ContextAnswer.java` and `harness/AgentLoop.java`; "now" becomes the start time of the run (research R14)
- [ ] T061 [US5] Create `harness/ActiveRuns.java` and `harness/ResumeService.java`: used steps, tokens and cost stay, the time starts again (FR-031), only one request continues a run
- [ ] T062 [US5] Delete the `MODEL` and `READ` steps, but never a `CHANGE` step (FR-032), when a run ends, 23 hours after the last one, at the start of the app, and on disconnect in `security/GoogleConnectionService.java` (FR-033, research R15); tests in `api/ResumeTests.java` and `api/DisconnectTests.java`
- [ ] T063 [US5] Add `POST /api/runs/{id}/resume` to `api/RunController.java` and `canContinue` to `api/ConversationController.java` (contracts/rest-api.md)
- [ ] T064 [US5] Write `api/ResumeTests.java`: a stop after each step, with the same answer and no second model call; ended run, run of another user, two attempts at once, expired run, updated app, a stand-in change that is not made twice and whose record is still there after the run has ended
- [ ] T065 [P] [US5] Add the interrupted question to `frontend/lib/conversation.ts` and its test: after `NO_REPLY` the question stays in the conversation instead of going back into the box, the page asks for the latest conversation until the backend answers, and the question is shown once (FR-030)
- [ ] T066 [US5] Add the restart icon with a text label to `frontend/components/Chat.tsx` and the action to `frontend/app/actions.ts` (FR-030); test in `frontend/components/Chat.test.ts`

## Phase 13: User Story 6 - Keep the goal in a long investigation (P2)

**Goal**: plan, shorter history, progress file. **Independent test**: more text than the history space holds.

- [ ] T067 [P] [US6] Write the prompts `agent-plan/v1/` and `agent-summary/v1/`
- [ ] T068 [P] [US6] Write tests in `harness/PlannerTests.java`: data-model.md `PlanStep.action`, `PlanStep.done_when`, `PlanStep.status`; a failed step leads to a new plan, at most twice; planning gets no action that changes something
- [ ] T069 [P] [US6] Write tests in `harness/HistoryTests.java`: threshold, old results first, question, finish condition and source IDs stay, `NO_SPACE`, settings outside 0.70 to 0.80 are refused
- [ ] T070 [US6] Create `harness/Planner.java` and use it in `harness/AgentLoop.java` (data-model.md `PlanStep.action`, `PlanStep.done_when`, `PlanStep.status`)
- [ ] T071 [US6] Create `harness/History.java` with the settings `app.agent.history-tokens` and `app.agent.compact-at` (data-model.md, Settings) and use it in `harness/AgentLoop.java`; record the `AGENT` spans `plan` and `compaction` with tokens before and after (FR-037, FR-038)
- [ ] T072 [US6] Create `harness/ProgressFile.java` (data-model.md, Progress file), add `var/` to `.gitignore`, and delete the file with the saved steps; tests in `harness/ProgressFileTests.java`, also that a new context finds the next step from it (FR-036)
- [ ] T073 [US6] Write whole runs in `api/AgentTests.java`: a history that is shortened and still gives the right answer; no private text in the progress file
- [ ] T074 [US6] Save one summary from made-up mail with its token counts in `evaluation/compaction/` through `live/LiveAgentTests.java`, and add the folder to `evaluation/README.md`

## Phase 14: End of CDL-31

- [ ] T075 [P] Update `docs/03-architecture.md`, `docs/04-data-model.md`, `docs/05-api-spec.md`, `docs/06-security.md`, `docs/07-ui-design.md`, `docs/08-test-and-evaluation-plan.md`, `docs/project-summary.md` and the class notes of the changed classes
- [ ] T076 Run `verify` and the frontend checks, and record the results in `docs/08-test-and-evaluation-plan.md`
- [ ] T077 Do row 10 of quickstart.md with the user, save the trace of the continued run without private text, tick the CDL-31 criteria in `docs/backlog.md` and close the ticket

## Dependencies

- CDL-52, CDL-15, CDL-17, CDL-31, in this order. Each ticket ends with its own check and can be used without the next one.
- T027 decides the model before T031 to T044.
- US7 comes before US3, because the answer to a question needs the conversation. US1 comes before US2. US5 comes before US6,
  because plan and summary are saved steps too.
- Tests of a story come before its code.

## Parallel examples

- CDL-52: T001 and T002; T006, T007 and T008; T016 next to the backend tasks once contracts/rest-api.md is fixed.
- CDL-15: T031 and T032; T045 and T046. CDL-17: T048, T049, T050 and T055. CDL-31: T067, T068 and T069.

## Implementation strategy

CDL-52 is the first usable increment (T001 to T024): asking on, reload and the question for the source work with the direct
lookup alone. Stop after each ticket and check it with the user.
