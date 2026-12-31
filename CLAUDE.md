# Claude Duet Lite

Project principles and controls (always apply):

@.specify/memory/constitution.md

## How work runs
- **Jira decides what to do.** Before starting work, or when asked what is next, check Jira with the
  `jira` skill. Never pick work from memory or from the dates in the documents.
- **Spec Kit for all development.** A ticket that changes application code needs a spec, plan and
  tasks made with the `/speckit-*` commands before the code. Never write those files by hand, and
  never skip a step without telling the user.
- **The user runs `/speckit-clarify`.** After `/speckit-specify`, stop and ask the user to run it. Never
  run it or answer its questions yourself, and do not start `/speckit-plan` before the user has done it.
- **When the plan changes** (scope, dates, priorities, specs, criteria), check the affected Jira
  tickets, then update `docs/backlog.md` or the spec first and Jira second, in the same session.
- Keep Jira status current as tasks start and finish.

## Code map
Path of a chat message:

```text
Chat.tsx -> app/actions.ts -> lib/api.ts -> RunController -> ConversationService -> RunService
  -> RequestAnalyzer (the model describes) -> PolicyEngine (code selects the path)
  -> DirectLookup | AgentLoop | BriefWorkflow | ReplyWorkflow | NewEmailWorkflow | EventWorkflow | OwnEventWorkflow | ContextAnswer | ReviewOrchestrator (two Workers)
  -> ToolExecutor -> McpToolClient -> McpServerConfig -> GmailConnector | CalendarConnector
  -> CompletionCheck -> reply with its sources
```

Path of a message that the app starts itself (email watch, only reads email):

```text
SignalListener (signal of Gmail) -> EmailWatch | UpdateTimer (every hour) -> HourlyUpdate
  -> ToolExecutor -> … -> GmailConnector; EmailPriorities | UpdateWriter -> AppMessages (into the latest conversation)
Chat.tsx (every 5 s) -> app/chat/messages/route.ts -> lib/api.ts -> MessageController
```

Path of the buttons **Approve and send** and **Approve and create**, without a model:

```text
EmailCard.tsx -> app/actions.ts -> lib/api.ts -> ApprovalController -> EmailSender -> ApprovalService (one decision)
  -> ToolExecutor.callApproved -> McpToolClient -> McpServerConfig -> GmailConnector.sendReply | sendNew

EventsCard.tsx -> … -> ApprovalController -> EventMaker (reads the calendar again) -> ApprovalService (one decision)
  -> ToolExecutor.callApproved -> … -> CalendarConnector.create | move
```

### Backend: `backend/src/main/java/com/claudeduet/`

| Package | What it does | Open first |
|---|---|---|
| `api` | REST endpoints, no business rules | `RunController` (send, resume), `ConversationController`, `SourceController`, `ConnectionController`, `ApprovalController` (buttons of a card), `MessageController` (messages of the app) |
| `conversation` | Receives a message, keeps the chat and the emails and events it named, continues interrupted runs | `ConversationService`, `ConversationContext`, `ResumeService` |
| `routing` | Describes a request, selects its path, starts and ends the run | `RunService`, `RequestAnalyzer`, `PolicyEngine`, `WorkflowRegistry` |
| `harness` | Paths of one read (`DirectLookup`) and of several reads (`AgentLoop`), with plan, compaction, repeat check and saved steps | `AgentLoop`, `DirectLookup`, `Planner`, `History`, `StepLog` |
| `approval` | Cards that wait for the user, sending an approved email once, creating or moving approved events once | `ApprovalService`, `EmailSender`, `EventMaker`, `EventToMove`, `EventRules`, `SameMeeting`, `Fingerprint` |
| `workflows` | Daily brief and urgent emails, in five fixed stages; a reply to one email, a new email to a typed address, an event from an email and events that the user describes, up to the card | `EventWorkflow`, `OwnEventWorkflow`, `OwnEventReader`, `MeetingReader`, `MeetingProposals`, `EmailTarget`, `ReplyWorkflow`, `ReplyWriter`, `NewEmailWorkflow`, `TypedAddresses`, `BriefWorkflow`, `EmailPriorities`, `EmailRanker`, `BriefWriter`, `BriefText` |
| `watch` | Email watch: waits for signals of Gmail, reports urgent email at once and the rest once an hour, saves its messages | `EmailWatch`, `SignalListener`, `HourlyUpdate`, `AppMessages`, `WatchText` |
| `agent` | Workers of a multi-agent review: brief, reads, checked findings | `Worker`, `WorkerBrief`, `FindingCheck` |
| `orchestrator` | Review of emails and calendar: reads topic and days, runs both workers at the same time, compares their findings, writes the report | `ReviewOrchestrator`, `ReviewScope`, `FindingPairs`, `ReviewText` |
| `skills` | Finds, chooses and loads the app's own Skills | `SkillService`, `SkillSelector`, `SkillLibrary` |
| `grounding` | Labels what was read, finds quotes, decides whether an answer has evidence | `CompletionCheck`, `ReadItems`, `Passages`, `ContextAnswer` |
| `mcp` | The tools, and the only checked way to call them | `ToolExecutor`, `ToolPolicy`, `ToolDefinitions`, `McpServerConfig` |
| `connectors` | Reads Gmail and Calendar, sends an approved email, creates or moves an approved event, waits for signals of Gmail: limits, retries, errors, kept emails | `GoogleCalls`, `gmail/GmailConnector`, `gmail/KeptEmails`, `gmail/GmailSignals`, `calendar/CalendarConnector` |
| `llm` | Model calls, model for each prompt, output checks, budget of a run | `OpenRouterClient`, `CheckedCall`, `RunBudget`, `PromptTemplate` |
| `security` | Google sign-in, sessions, token encryption | `SecurityConfig`, `GoogleConnectionService`, `TokenCipher` |
| `persistence` | JPA entities and repositories | `Run`, `Span`, `Evidence`, `KeptEmail`, `RunStep`, `Approval`, `OutgoingEmail`, `CalendarChange`, `FoundEmail`, `EmailWatchState` |
| `observability` | Records tool calls and model calls without content | `AuditTrail`, `ModelCallRecorder` |
| `evaluation` | Command-line programs that measure the model | `Evaluation`, `AttackEvaluation`, `SkillTriggers` |
| `common` | Retry delay, the user's clock, words of a title | `Backoff`, `UserClock`, `TitleWords` |

Under `backend/src/main/resources/`: `application.properties` (settings, limits, default models),
`prompts/NAME/VERSION/` (system.md, user.md, schema.json), `skills/` (the app's own Skills),
`db/migration/` (Flyway).

Tests mirror the packages in `backend/src/test/java/com/claudeduet/`. `support/` has the fakes
(`FakeGoogle`, `FakeModel`) and `IntegrationTest`; `live/` has manual tests with the real model.

### Frontend: `frontend/`

| Place | What it does |
|---|---|
| `app/` | Pages: `page.tsx` (home, connection), `chat/page.tsx`; server actions in `actions.ts`; new messages of the app in `chat/messages/route.ts` |
| `components/` | `Chat.tsx`, `Sources.tsx` (sources below a reply), `EmailCard.tsx` (email to approve), `EventsCard.tsx` (events to approve), `ConnectionCard.tsx`, `BackendStatus.tsx` |
| `lib/api.ts` | The only calls to the backend, on the server side |
| `lib/conversation.ts`, `lib/source.ts`, `lib/card.ts`, `lib/events.ts` | Rules and texts of the page, with tests next to them |

### Other folders
- `specs/`: one folder per feature (spec, plan, tasks, contracts).
- `evaluation/`: made-up cases, model answers and reports.
- `docs/class-notes/`: one note per backend class; `docs/diagrams/`: architecture, classes, sequences.
- `docs/adr/`: decisions; `docs/03-architecture.md`: what each package may not do.
- `.claude/skills/`: skills for developing this project, not those of the app.

Update this map in the same change when a package, a main class or the path of a message changes.

## Where to look
- New to the project: read `docs/project-summary.md` first (overview, tech stack, folders).
- How to work: skills `jira`, `frontend-dev`, `backend-dev`, `testing`.
- Ticket definitions: `docs/backlog.md`; status and dates: Jira. Spec flow: `docs/spec-workflow.md`.
- Setup and run: `docs/09-runbook.md`.

## Secrets
Never read, print or edit `.env` files (`.env.example` is fine). Ask the user to do it.
