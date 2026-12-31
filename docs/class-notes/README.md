# Ghi chú từng class (backend)

Ghi chú cho 201 class trong `backend/src/main/java/com/claudeduet`, theo cùng một mẫu 7 mục. Viết theo code ngày 30/12/2026. Ghi chú mới viết bằng tiếng Anh. Khi ghi chú và code khác nhau thì code đúng.

Không gồm: class test, các file `package-info.java`, và frontend (viết bằng hàm TypeScript, không phải class).

## Nên đọc theo thứ tự nào

Bắt đầu từ 9 class này, vì chúng tạo thành luồng chính `POST /api/runs`:

1. [RunController](api/RunController.md): cửa vào.
2. [ConversationService](conversation/ConversationService.md): nhận tin nhắn, nạp hội thoại, lưu run.
3. [RunService](routing/RunService.md): điều phối cả luồng.
4. [RequestAnalyzer](routing/RequestAnalyzer.md): nhờ model mô tả yêu cầu.
5. [CheckedCall](llm/CheckedCall.md): gọi model, kiểm tra, cho sửa một lần.
6. [OutputValidator](llm/OutputValidator.md): ba bước kiểm tra câu trả lời.
7. [PolicyEngine](routing/PolicyEngine.md): code quyết định cách xử lý.
8. [ModelCallRecorder](observability/ModelCallRecorder.md): ghi lại từng lần gọi model.
9. [Run](persistence/Run.md): trạng thái và kết quả được lưu.

## Luồng chính: xử lý một yêu cầu

```mermaid
flowchart TD
  RC[RunController] --> CV[ConversationService]
  CV --> CX[ConversationContext]
  CV --> RS[RunService]
  RS --> RA[RequestAnalyzer]
  RA --> CC[CheckedCall]
  CC --> PT[PromptTemplate]
  CC --> BC[BudgetedCall] --> MC[ModelClient / OpenRouterClient]
  CC --> OV[OutputValidator]
  BC -. báo mỗi lần gọi .-> MR[ModelCallRecorder] --> SP[(Span, Run)]
  RS --> PE[PolicyEngine]
  PE --> WR[WorkflowRegistry]
  RS -- ANSWER_FROM_CONTEXT --> CA[ContextAnswer]
  RS -- DIRECT_TOOL --> DL[DirectLookup]
  DL --> CC
  DL --> TE[ToolExecutor]
  RS -- SINGLE_AGENT --> AL[AgentLoop]
  AL --> TE
  AL --> CC
  RS -- WORKFLOW email-reply --> RW[ReplyWorkflow] --> TE
  RS -- WORKFLOW new-email --> NW[NewEmailWorkflow] --> TA[TypedAddresses]
  RS -- WORKFLOW email-event --> EW[EventWorkflow] --> ET[EmailTarget] --> TE
  EW --> MD[MeetingReader] --> CC
  EW --> MP[MeetingProposals] --> EV[EventToMove]
  RS -- WORKFLOW own-event --> OW[OwnEventWorkflow] --> OR[OwnEventReader] --> CC
  OW --> MP
  RW --> CC
  RS -- MULTI_AGENT --> RO[ReviewOrchestrator] --> WK[2 x Worker]
  WK --> TE
  WK --> CC
  AL --> AG[AgentTools, RepeatCheck, ReadItems]
  CA & DL --> EA[EntryAnswerer]
  EA --> CC
  EA --> FE[FoundEntries]
  RS --> DB[(Run, RouteDecision, Evidence)]
```

## Luồng duyệt và gửi thư trả lời

```mermaid
flowchart TD
  RW[ReplyWorkflow] -- Draft --> RS[RunService] --> AS[ApprovalService] --> DB[(Approval, OutgoingEmail)]
  AC[ApprovalController: nút bấm] --> ES[EmailSender]
  ES --> AS
  ES --> TE["ToolExecutor.callApproved()"] --> MC[McpToolClient] --> G["GmailConnector.sendReply() or sendNew()"]
  ES -. câu trả lời bị mất .-> FS["GmailConnector.findSent()"]
```

## Luồng duyệt và tạo sự kiện

```mermaid
flowchart TD
  BW[BriefWorkflow hoặc EventWorkflow] --> MR[MeetingReader: model đọc cuộc họp] --> MP[MeetingProposals: code kiểm tra]
  OW[OwnEventWorkflow] --> OR[OwnEventReader: model đọc lời người dùng] --> MP
  MP -- EventsDraft --> RS[RunService] --> AS[ApprovalService] --> DB[(Approval, CalendarChange)]
  AC[ApprovalController: nút bấm] --> EM[EventMaker]
  EM --> AS
  EM --> EC[EventCalendar: đã có trong lịch chưa]
  EM --> TE["ToolExecutor.callApproved()"] --> C["CalendarConnector.create()"]
  EM -. câu trả lời bị mất .-> FE["CalendarConnector.exists()"]
```

## Luồng đăng nhập Google

```mermaid
flowchart TD
  SC[SecurityConfig] --> RAC[RequestAuthorizedClients]
  SC --> SH[GoogleSignInHandler]
  RAC -. token trong một request .-> SH
  SH --> CS[GoogleConnectionService]
  CS --> TC[TokenCipher]
  CS --> TK[GoogleTokenClient]
  CS --> DB[(AppUser, OAuthCredential)]
  SH --> SU[SessionUser trong session]
```

## Luồng đọc Gmail và Calendar

```mermaid
flowchart TD
  TE[ToolExecutor] --> MC[McpToolClient] --> MS[McpServerConfig]
  TE --> AU[AuditTrail]
  MS --> G & C
  G[GmailConnector] --> GC[GoogleCalls]
  C[CalendarConnector] --> GC
  GC --> AT[GoogleAccessTokens]
  AT --> CS[GoogleConnectionService]
  AT --> TK[GoogleTokenClient]
  G & C --> RR[ReadResult chứa EvidenceRecord]
```

## The email watch

```mermaid
flowchart TD
  GS[GmailSignals] --> SL[SignalListener] --> EW[EmailWatch]
  UT[UpdateTimer] --> HU[HourlyUpdate] --> UW[UpdateWriter]
  EW --> TE[ToolExecutor]
  EW --> EP[EmailPriorities] --> ER[EmailRanker]
  EW & HU --> RP[Report] --> TE
  EW & HU --> DB[(FoundEmail, EmailWatchState)]
  EW & HU --> AM[AppMessages] --> RUN[(Run, Evidence)]
  MC[MessageController] --> RUN
```

## Luồng đo chất lượng

```mermaid
flowchart LR
  CS[CaseSet] --> E[Evaluation]
  AS[AttackSet] --> AE[AttackEvaluation]
  E & AE --> SA[SavedAnswers]
  SA --> ET[EvaluationTask]
  ET --> M[Code thật của app và model]
  E --> ER[EvaluationReport]
  AE --> AR[AttackReport]
```

## Class đã viết nhưng chưa có luồng nào của app dùng

| Class | Hiện chỉ được gọi từ |
|---|---|
| `GmailConnector.get()` và `MessageText` (mở cả một email) | Test |
| `SkillService`, `SkillSession` | Test |
| `EmailAnalyzer`, `EmailRules`, `EmailAnalysis`, `Email` | Chương trình đo trong `evaluation`, và test |
| `SkillSelector` | `SkillTriggers`, `SkillSession`, và test |

App đã trả lời được câu hỏi chỉ cần đọc một nguồn một lần (`DIRECT_TOOL`, class `DirectLookup`), và câu hỏi tiếp mà thông tin đã lưu là đủ (`ANSWER_FROM_CONTEXT`, class `ContextAnswer`). Câu cần đọc nhiều lần do `AgentLoop` trả lời (`SINGLE_AGENT`), báo cáo trong ngày do `BriefWorkflow` làm (`WORKFLOW`), còn việc xem riêng email và lịch rồi so sánh do `ReviewOrchestrator` làm với hai `Worker` (`MULTI_AGENT`).

## Ví dụ mẫu

Mỗi ghi chú có một ví dụ ở cuối mục 3 (`### Example`), nếu có ví dụ giúp dễ hiểu hơn: JSON mà model trả về, đầu vào và đầu ra của một hàm, hoặc một dòng trong database. Ví dụ, `RequestAnalyzer` nhận câu "What is my latest email" và model trả về:

```json
{ "intent": "LOOKUP", "required_capabilities": ["gmail"], "confidence": 0.95, "…": "…" }
```

Khi viết ghi chú mới:

- Thêm ví dụ cùng lúc với ghi chú, và sửa ví dụ khi code thay đổi.
- Giá trị phải khớp với code. Dấu `…` là phần được lược bớt.
- Chỉ dùng dữ liệu tự đặt như `lan@example.com`, không dùng email hay lịch thật, vì repo là công khai.
- Bỏ qua nếu ví dụ không giúp ích. Hiện 4 ghi chú không có ví dụ: `BackendApplication`, `EvaluationRun`, `OAuthCredentialRepository`, `RouteDecisionRepository`.

## Về mục 7 "My Understanding"

Mục này là bản nháp. Hãy tự viết lại bằng lời của mình: nếu viết được mà không cần nhìn code thì đã hiểu class đó.

## Từ dùng trong ghi chú

| Từ | Nghĩa |
|---|---|
| Run | Một yêu cầu của người dùng và kết quả của nó |
| Pattern | Cách xử lý: `WORKFLOW`, `SINGLE_AGENT`, `MULTI_AGENT`, `DIRECT_TOOL`, `ANSWER_FROM_CONTEXT`, `CLARIFY`, `DENY` |
| Span | Một dòng ghi vết cho một bước của run |
| Scope | Quyền mà Google đã cấp |
| Refresh token / access token | Khóa dài hạn (lưu, có mã hóa) / khóa ngắn hạn (chỉ ở bộ nhớ) |
| Evidence | Bằng chứng có nguồn: một email hoặc một sự kiện |

## Danh sách class

Mỗi class một file, thư mục giống package trong code.

### Gốc (1)

| Class | Tồn tại để |
|---|---|
| [BackendApplication](BackendApplication.md) | Khởi động ứng dụng Spring Boot |

### `api` (10)

| Class | Tồn tại để |
|---|---|
| [ConnectionController](api/ConnectionController.md) | Cho frontend biết và thay đổi trạng thái kết nối Google và session |
| [RunController](api/RunController.md) | Nhận yêu cầu của người dùng qua `POST /api/runs` |
| [ConversationController](api/ConversationController.md) | Show the latest conversation again after a reload |
| [SourceResponse](api/SourceResponse.md) | One line below a reply for each source |
| [WorkerResponse](api/WorkerResponse.md) | Tell the chat page what each helper of a review did |
| [SourceController](api/SourceController.md) | Open a source and show exactly the words behind the answer |
| [ApprovalController](api/ApprovalController.md) | Take the two buttons of a card |
| [MessageController](api/MessageController.md) | Give an open page the messages that the app wrote itself |
| [MessageResponse](api/MessageResponse.md) | Describe one message of the chat for the page |
| [CardResponse](api/CardResponse.md) | Describe a card for the page |

### `conversation` (5)

| Class | Exists to |
|---|---|
| [ConversationService](conversation/ConversationService.md) | Receive a message, load its conversation and save it before any model is asked |
| [ConversationContext](conversation/ConversationContext.md) | Hold what a message may refer to: earlier exchanges and known items |
| [KnownItem](conversation/KnownItem.md) | Be one known email or event with its label, such as `S1` |
| [InvalidConversationException](conversation/InvalidConversationException.md) | Say that a `conversationId` cannot be used |
| [ResumeService](conversation/ResumeService.md) | Continue an interrupted run when the user asks for it, and end old ones |

### `routing` (7)

| Class | Tồn tại để |
|---|---|
| [RunService](routing/RunService.md) | Điều phối toàn bộ vòng đời của một run: tạo, phân tích, chọn pattern, kết thúc |
| [RequestAnalyzer](routing/RequestAnalyzer.md) | Nhờ model mô tả yêu cầu bằng một cấu trúc cố định |
| [RequestAnalysis](routing/RequestAnalysis.md) | Chứa mô tả của model về một yêu cầu |
| [PolicyEngine](routing/PolicyEngine.md) | Chọn pattern xử lý bằng luật cố định, không dùng model |
| [WorkflowRegistry](routing/WorkflowRegistry.md) | Giữ danh sách các công việc đã biết và lặp lại |
| [Capability](routing/Capability.md) | Liệt kê những gì một yêu cầu có thể cần: `GMAIL`, `CALENDAR` |
| [RunActiveException](routing/RunActiveException.md) | Another request is handling this run |

### `common` (3)

| Class | Tồn tại để |
|---|---|
| [Backoff](common/Backoff.md) | Say how long to wait before the next try |
| [UserClock](common/UserClock.md) | Give the clock in the time zone of the user |
| [TitleWords](common/TitleWords.md) | Give the words of a title that tell meetings apart |

### `llm` (17)

| Class | Tồn tại để |
|---|---|
| [CheckedCall](llm/CheckedCall.md) | Gọi model với một prompt, kiểm tra câu trả lời, và cho sửa đúng một lần |
| [BudgetedCall](llm/BudgetedCall.md) | Make the model calls of one prompt in one run: limits, retries, records |
| [PromptTemplate](llm/PromptTemplate.md) | Nạp một phiên bản prompt từ file và điền giá trị vào |
| [OutputValidator](llm/OutputValidator.md) | Kiểm tra câu trả lời của model qua ba bước: JSON, schema, luật nghiệp vụ |
| [ModelClient](llm/ModelClient.md) | Định nghĩa cách gửi tin nhắn tới model và nhận chữ về |
| [OpenRouterClient](llm/OpenRouterClient.md) | Gọi API OpenRouter và yêu cầu câu trả lời theo JSON schema |
| [ModelCallListener](llm/ModelCallListener.md) | Báo cho bên ngoài về mỗi lần gọi model |
| [ModelException](llm/ModelException.md) | Báo rằng cuộc gọi model không cho câu trả lời dùng được |
| [RunBudget](llm/RunBudget.md) | Hold what one run may still use: time, steps, tokens, cost and extra tries |
| [RunBudgets](llm/RunBudgets.md) | Create the budget of a run from the settings |
| [CircuitBreaker](llm/CircuitBreaker.md) | Leave a model alone for a while when it keeps failing |
| [EmailAnalyzer](llm/EmailAnalyzer.md) | Biến một email thành bản ghi đã kiểm tra |
| [EmailRules](llm/EmailRules.md) | Kiểm tra các luật nghiệp vụ của bản ghi email |
| [Email](llm/Email.md) | Chứa đúng những phần của email mà model được xem |
| [EmailAnalysis](llm/EmailAnalysis.md) | Chứa những gì model tìm thấy trong một email |
| [SavedCalls](llm/SavedCalls.md) | Let a model call ask first whether its answer is saved |
| [CannotContinueException](llm/CannotContinueException.md) | A saved step does not fit this version of the app |

### `security` (11)

Luồng đăng nhập từng bước: [Authentication](../Authentication.md).

| Class | Tồn tại để |
|---|---|
| [SecurityConfig](security/SecurityConfig.md) | Quy định ai được gọi địa chỉ nào và cấu hình đăng nhập Google |
| [GoogleSignInHandler](security/GoogleSignInHandler.md) | Hoàn tất đăng nhập Google và đưa trình duyệt về frontend |
| [RequestAuthorizedClients](security/RequestAuthorizedClients.md) | Chuyển token của Google tới handler trong phạm vi một request |
| [SessionUser](security/SessionUser.md) | Là toàn bộ những gì session biết về người dùng |
| [GoogleConnectionService](security/GoogleConnectionService.md) | Chứa mọi luật về kết nối Google duy nhất |
| [GoogleTokenClient](security/GoogleTokenClient.md) | Gọi hai địa chỉ của Google: đổi refresh token lấy access token, và hủy token |
| [GoogleAccessTokens](security/GoogleAccessTokens.md) | Cung cấp access token còn hạn, và chỉ giữ nó trong bộ nhớ |
| [TokenCipher](security/TokenCipher.md) | Mã hóa refresh token trước khi lưu |
| [GoogleAccessException](security/GoogleAccessException.md) | Báo rằng không lấy được access token |
| [McpSecret](security/McpSecret.md) | Prove that a call to `/mcp` comes from this backend |
| [AccountMismatchException](security/AccountMismatchException.md) | Báo rằng đã có một tài khoản Google khác đang kết nối |

### `connectors` (6)

Các tool MCP gọi chúng. `DirectLookup` và `AgentLoop` dùng chúng.

| Class | Tồn tại để |
|---|---|
| [GoogleCalls](connectors/GoogleCalls.md) | Là đường duy nhất để đọc dữ liệu từ Google |
| [ReadResult](connectors/ReadResult.md) | Chứa kết quả của một lần đọc |
| [EvidenceRecord](connectors/EvidenceRecord.md) | Biểu diễn một mục có thể trích nguồn, từ mail hoặc lịch |
| [SourceType](connectors/SourceType.md) | Cho biết bằng chứng đến từ đâu: `GMAIL` hoặc `CALENDAR` |
| [ConnectorException](connectors/ConnectorException.md) | Báo một lần đọc thất bại, với mã lỗi ổn định |
| [HtmlText](connectors/HtmlText.md) | Đổi HTML thành chữ thường |

### `connectors.gmail` (6)

| Class | Tồn tại để |
|---|---|
| [GmailConnector](connectors/gmail/GmailConnector.md) | Tìm và mở email của người dùng, chỉ đọc |
| [KeptEmails](connectors/gmail/KeptEmails.md) | Keep emails that were read, encrypted, with their ranking |
| [GmailSignals](connectors/gmail/GmailSignals.md) | Learn from Google that something changed in the mailbox |
| [GmailQuery](connectors/gmail/GmailQuery.md) | Mô tả điều kiện tìm email và tạo chuỗi tìm kiếm an toàn |
| [MessageText](connectors/gmail/MessageText.md) | Tìm phần chữ đọc được trong một email |
| [OutgoingMessage](connectors/gmail/OutgoingMessage.md) | Build the email that is sent, for exactly one recipient |

### `connectors.calendar` (4)

| Class | Tồn tại để |
|---|---|
| [CalendarConnector](connectors/calendar/CalendarConnector.md) | Liệt kê sự kiện trong lịch chính, và tạo hoặc dời sự kiện đã được duyệt |
| [CalendarRange](connectors/calendar/CalendarRange.md) | Mô tả khoảng thời gian cần xem lịch |
| [FoundEvent](connectors/calendar/FoundEvent.md) | Say whether one event has guests or repeats, and its version |
| [NewEvent](connectors/calendar/NewEvent.md) | Hold the values of one event to create, without guests |

### `mcp` (8)

How a call runs, step by step: [MCP in this project](../mcp.md). `DirectLookup` uses `gmail_search_messages` and `calendar_list_events`; `AgentLoop` uses all three tools.

| Class | Exists to |
|---|---|
| [ToolExecutor](mcp/ToolExecutor.md) | Be the only way to call a tool: validate, authorize, call, record |
| [ToolDefinitions](mcp/ToolDefinitions.md) | Be the one list of tools, with schemas and checks |
| [ToolPolicy](mcp/ToolPolicy.md) | Say which tools an agent may use, why, and how risky each one is |
| [McpToolClient](mcp/McpToolClient.md) | Call the tools of our own MCP server |
| [McpServerConfig](mcp/McpServerConfig.md) | Run the MCP server inside the backend |
| [ToolResult](mcp/ToolResult.md) | Carry the answer of one tool call, good or bad |
| [AppStoppingException](mcp/AppStoppingException.md) | The app is being stopped; the run stays open |
| [SavedReads](mcp/SavedReads.md) | Let a read of a continued run find the same items as before |

### `harness` (10)

| Class | Purpose |
|---|---|
| [DirectLookup](harness/DirectLookup.md) | Answers a question that needs one read of one source: search values, one tool call, answer with sources |
| [AgentLoop](harness/AgentLoop.md) | Answers a question that needs several reads: the model proposes, code checks, runs and stops |
| [AgentTools](harness/AgentTools.md) | The tools as the model sees them |
| [RepeatCheck](harness/RepeatCheck.md) | Notices an agent that goes in circles |
| [Outcome](harness/Outcome.md) | How a path ended: status, reason, reply and the sources to save |
| [StepLog](harness/StepLog.md) | Remembers the finished steps of a run, so that it can continue |
| [ActiveRuns](harness/ActiveRuns.md) | Knows which runs are being handled right now |
| [Planner](harness/Planner.md) | Plans the reads; code decides when a step is done |
| [History](harness/History.md) | Keeps the messages of an agent within a fixed space |
| [SearchValues](harness/SearchValues.md) | Turn a request into the checked values of one search |

### `workflows` (18)

The daily brief. The stages as a picture: [daily brief workflow](../diagrams/daily-brief-workflow.md)

| Class | Purpose |
|---|---|
| [BriefWorkflow](workflows/BriefWorkflow.md) | Runs the five stages of the daily brief in a fixed order |
| [BriefFacts](workflows/BriefFacts.md) | Periods, order of meetings, clashes: everything that needs no model |
| [EmailPriorities](workflows/EmailPriorities.md) | Find the priority of emails: the kept one, or a new one |
| [EmailRanker](workflows/EmailRanker.md) | Lets the model rank emails and checks its quotes |
| [BriefWriter](workflows/BriefWriter.md) | Lets the model write the sentences and checks them |
| [BriefText](workflows/BriefText.md) | Puts the text together and numbers the sources |
| [ReplyWorkflow](workflows/ReplyWorkflow.md) | From a request for a reply to a card; cannot send |
| [ReplyWriter](workflows/ReplyWriter.md) | Let the model write the text of a reply |
| [NewEmailWorkflow](workflows/NewEmailWorkflow.md) | From a request for a new email to a card; sees no email or event |
| [NewEmailWriter](workflows/NewEmailWriter.md) | Let the model write subject and text of a new email |
| [TypedAddresses](workflows/TypedAddresses.md) | Select the recipient from what the user typed |
| [EventWorkflow](workflows/EventWorkflow.md) | From a request about one email to a card with an event; cannot create |
| [OwnEventWorkflow](workflows/OwnEventWorkflow.md) | From events that the user describes to a card, or to a corrected card; cannot create |
| [OwnEventReader](workflows/OwnEventReader.md) | Let the model read the user's own message and check its words |
| [EmailTarget](workflows/EmailTarget.md) | Find the one email that a request is about |
| [MeetingReader](workflows/MeetingReader.md) | Let the model read the meetings of emails and check its words |
| [MeetingProposals](workflows/MeetingProposals.md) | Decide in code which meetings go on the card |
| [EventText](workflows/EventText.md) | Say in words what was found and what is unclear |

### `grounding` (6)

| Class | Purpose |
|---|---|
| [FoundEntries](grounding/FoundEntries.md) | The emails or events that were found: for the prompt, and as source lines for the user |
| [ReadItems](grounding/ReadItems.md) | Everything that one run of the agent has read, each with one label |
| [EntryAnswerer](grounding/EntryAnswerer.md) | Gets an answer from entries and checks that it names real ones |
| [ContextAnswer](grounding/ContextAnswer.md) | Answers from the saved details of the conversation, without a read |
| [CompletionCheck](grounding/CompletionCheck.md) | Decides in code whether a run may end as `COMPLETED` |
| [Passages](grounding/Passages.md) | Finds the words that a model copied from an email |

### `skills` (6)

Đây là Skill của chính app (`backend/src/main/resources/skills/`), không phải `.claude/skills/`. `BriefWorkflow` mở Skill `morning-brief` khi chạy báo cáo.

| Class | Tồn tại để |
|---|---|
| [SkillLibrary](skills/SkillLibrary.md) | Tìm, kiểm tra và cung cấp các Skill đi kèm app |
| [SkillSelector](skills/SkillSelector.md) | Cho model chọn Skill theo tên và mô tả |
| [SkillService](skills/SkillService.md) | Mở một phiên dùng Skill cho một run |
| [SkillSession](skills/SkillSession.md) | Dẫn một run qua các bước cố định: tìm thấy, chọn, nạp, đọc file phụ |
| [Skill](skills/Skill.md) | Chứa phần tóm tắt của một Skill mà không có nội dung |
| [InvalidSkillChoiceException](skills/InvalidSkillChoiceException.md) | Báo rằng model đã hai lần nêu một Skill không hợp lệ |

### `watch` (8)

The email watch (CDL-47): the app itself looks for new email and writes into the chat.

| Class | Purpose |
|---|---|
| [SignalListener](watch/SignalListener.md) | Wait for the signals of Gmail, and start the checks |
| [EmailWatch](watch/EmailWatch.md) | One check for new email, from the search to the message |
| [HourlyUpdate](watch/HourlyUpdate.md) | One message an hour about email that is not urgent |
| [UpdateTimer](watch/UpdateTimer.md) | Start the hourly message |
| [UpdateWriter](watch/UpdateWriter.md) | Let the model write one short text for each email |
| [Report](watch/Report.md) | Collect the emails of one message with their sources |
| [WatchText](watch/WatchText.md) | Write the messages in English or Vietnamese |
| [AppMessages](watch/AppMessages.md) | Create the runs of the watch, and turn them into messages |

### `persistence` (32)

Flyway tạo bảng, Hibernate chỉ kiểm tra (`ddl-auto=validate`). Thêm hoặc đổi một trường thì phải viết migration mới. Bảng dữ liệu: [data model](../04-data-model.md).

| Class | Tồn tại để |
|---|---|
| [AppUser](persistence/AppUser.md) | Đại diện cho người dùng trong app |
| [AppUserRepository](persistence/AppUserRepository.md) | Đọc và ghi `AppUser` |
| [OAuthCredential](persistence/OAuthCredential.md) | Lưu kết nối Google |
| [OAuthCredentialRepository](persistence/OAuthCredentialRepository.md) | Đọc, ghi và xóa kết nối Google |
| [Run](persistence/Run.md) | Lưu một yêu cầu và kết quả của nó |
| [RunRepository](persistence/RunRepository.md) | Đọc, ghi `Run` và cộng chi phí của các lần gọi model |
| [Conversation](persistence/Conversation.md) | Keep messages of one user together |
| [ConversationRepository](persistence/ConversationRepository.md) | Read and save `Conversation` |
| [Evidence](persistence/Evidence.md) | Keep which email or event a reply named, without its text |
| [EvidenceRepository](persistence/EvidenceRepository.md) | Read and save `Evidence` |
| [EvidencePassage](persistence/EvidencePassage.md) | Where in an email the words are that an answer is based on |
| [EvidencePassageRepository](persistence/EvidencePassageRepository.md) | Read and save `EvidencePassage` |
| [KeptEmail](persistence/KeptEmail.md) | Hold one email that was read, encrypted |
| [KeptEmailRepository](persistence/KeptEmailRepository.md) | Read, change and delete kept emails |
| [EmailWatchState](persistence/EmailWatchState.md) | How far the email watch has come |
| [EmailWatchStateRepository](persistence/EmailWatchStateRepository.md) | Change that state with single statements |
| [FoundEmail](persistence/FoundEmail.md) | One found email and what became of it, without content |
| [FoundEmailRepository](persistence/FoundEmailRepository.md) | Change the list of found emails with single statements |
| [RouteDecision](persistence/RouteDecision.md) | Lưu pattern mà một run nhận được và lý do |
| [RouteDecisionRepository](persistence/RouteDecisionRepository.md) | Lưu và đọc `RouteDecision` |
| [RoutePattern](persistence/RoutePattern.md) | Liệt kê các cách xử lý một yêu cầu |
| [Span](persistence/Span.md) | Ghi vết một bước của run |
| [SpanRepository](persistence/SpanRepository.md) | Lưu và đọc các span |
| [RunStep](persistence/RunStep.md) | One finished step of a run |
| [RunStepRepository](persistence/RunStepRepository.md) | Reads, saves and deletes the steps |
| [ProgressFile](persistence/ProgressFile.md) | Plan and progress of an open run as a file, without private text |
| [Approval](persistence/Approval.md) | One approval and its state |
| [ApprovalRepository](persistence/ApprovalRepository.md) | Read approvals and change their state safely |
| [OutgoingEmail](persistence/OutgoingEmail.md) | The content of a card, with an encrypted text |
| [OutgoingEmailRepository](persistence/OutgoingEmailRepository.md) | Save, change and delete the content of cards |
| [CalendarChange](persistence/CalendarChange.md) | One event of a card, encrypted, with its result |
| [CalendarChangeRepository](persistence/CalendarChangeRepository.md) | Read events of cards and change their state safely |

### `approval` (18)

The card on which the user approves an email or calendar events, and what happens after the button. Decisions: [ADR 0013](../adr/0013-send-a-reply-after-approval.md) and [ADR 0014](../adr/0014-send-a-new-email-to-a-typed-address.md); events: [ADR 0006](../adr/0006-calendar-event-creation.md).

| Class | Exists to |
|---|---|
| [ApprovalService](approval/ApprovalService.md) | Keep the cards and decide which change is allowed |
| [EmailSender](approval/EmailSender.md) | Send an approved email once, and find out what became of it |
| [Fingerprint](approval/Fingerprint.md) | One value for everything that was approved |
| [Draft](approval/Draft.md) | The content of one email |
| [Card](approval/Card.md) | One view of an approval and its email or events |
| [InvalidContentException](approval/InvalidContentException.md) | A text or subject cannot be sent; the card stays open |
| [Proposal](approval/Proposal.md) | What a run can hand over for a card: an email or events |
| [EventsDraft](approval/EventsDraft.md) | The content of a card with one to five events |
| [EventValues](approval/EventValues.md) | Title, times, zone, place and description of one event |
| [EventInput](approval/EventInput.md) | One ticked event as the page sends it |
| [EventRules](approval/EventRules.md) | Check the values of an event |
| [SameMeeting](approval/SameMeeting.md) | Decide whether two events are the same meeting |
| [Busy](approval/Busy.md) | One event that is already in the calendar |
| [EventCalendar](approval/EventCalendar.md) | Read the calendar around proposed events |
| [EventToMove](approval/EventToMove.md) | Find the event that an email moves |
| [ExistingEvent](approval/ExistingEvent.md) | One event as it is now, and whether it may be moved |
| [EventMaker](approval/EventMaker.md) | Create or move approved events once, and find out what became of them |
| [InvalidEventsException](approval/InvalidEventsException.md) | Values cannot be created; the card stays open |

### `agent` (5)

The workers of a review: its task, its loop and the check of its findings. Decision: [ADR 0012](../adr/0012-two-workers.md).

| Class | Exists to |
|---|---|
| [WorkerBrief](agent/WorkerBrief.md) | Be the written task of one worker |
| [Worker](agent/Worker.md) | Carry out one brief: read, ask for more, write findings |
| [Finding](agent/Finding.md) | Hold one statement with its sources and proving words |
| [FindingCheck](agent/FindingCheck.md) | Decide which findings may be used |
| [WorkerResult](agent/WorkerResult.md) | Say what was found, what is missing and what was used |

### `orchestrator` (5)

| Class | Exists to |
|---|---|
| [ReviewOrchestrator](orchestrator/ReviewOrchestrator.md) | Do a whole review with two workers that run at the same time |
| [ScopeReader](orchestrator/ScopeReader.md) | Let the model read topic and days from the request |
| [ReviewScope](orchestrator/ReviewScope.md) | Hold topic and days, check them, and write the two briefs |
| [FindingPairs](orchestrator/FindingPairs.md) | Let the model say which findings are about the same meeting |
| [ReviewText](orchestrator/ReviewText.md) | Write the report in code, with both sides of a disagreement |

### `observability` (2)

| Class | Tồn tại để |
|---|---|
| [AuditTrail](observability/AuditTrail.md) | Record every tool call of a run |
| [ModelCallRecorder](observability/ModelCallRecorder.md) | Ghi lại mỗi lần gọi model của một run |

### `evaluation` (13)

Các chương trình dòng lệnh để đo chất lượng, không thuộc ứng dụng web. Chúng gọi model thật với dữ liệu tự tạo. Cách chạy: [evaluation/README.md](../../evaluation/README.md).

| Class | Tồn tại để |
|---|---|
| [Evaluation](evaluation/Evaluation.md) | Chạy bộ câu hỏi có nhãn với model thật và làm báo cáo |
| [EvaluationRun](evaluation/EvaluationRun.md) | Định nghĩa hai pha của một lần đo: hỏi model, rồi báo cáo |
| [EvaluationTask](evaluation/EvaluationTask.md) | Mô tả một loại case: app xử lý nó thế nào và chấm ra sao |
| [CaseSet](evaluation/CaseSet.md) | Đọc và kiểm tra các case có nhãn |
| [SavedAnswers](evaluation/SavedAnswers.md) | Lưu câu trả lời thô của một lần đo vào một file |
| [EvaluationReport](evaluation/EvaluationReport.md) | Tạo báo cáo Markdown từ các điểm |
| [EvidenceAnswerer](evaluation/EvidenceAnswerer.md) | Trả lời một câu hỏi bằng một lần gọi model, dựa trên email và sự kiện cho sẵn |
| [AttackEvaluation](evaluation/AttackEvaluation.md) | Đo xem model có bị email tấn công (prompt injection) điều khiển không |
| [AttackSet](evaluation/AttackSet.md) | Chứa email thường, email tấn công và mọi tổ hợp của chúng |
| [AttackReport](evaluation/AttackReport.md) | Tạo báo cáo Markdown của các lần tấn công |
| [PromptSamples](evaluation/PromptSamples.md) | Chạy các email mẫu qua prompt `email-analysis` và lưu đầu ra cùng log |
| [SkillTriggers](evaluation/SkillTriggers.md) | Đo xem model có chọn đúng Skill không |
| [PriorityCases](evaluation/PriorityCases.md) | Measure the ranking of ten made-up emails |
