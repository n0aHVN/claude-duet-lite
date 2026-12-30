# RunService

[Về mục lục](../README.md)

[RunService.java](../../../backend/src/main/java/com/claudeduet/routing/RunService.java) · `@Service`

## 1. Purpose (Mục đích)

- Tồn tại để: điều phối một run đã được lưu: phân tích, chọn pattern, thực hiện, kết thúc.
- Giải quyết: mọi yêu cầu phải được lưu và có trạng thái cuối rõ ràng, kể cả khi model lỗi.

## 2. Responsibilities (Trách nhiệm)

1. Nhận run đã lưu và ngữ cảnh từ `ConversationService`, tạo một `RunBudget` cho cả run.
2. Gọi `RequestAnalyzer`, rồi đưa kết quả cho `PolicyEngine`.
3. Chạy `ContextAnswer` khi pattern là `ANSWER_FROM_CONTEXT`, `DirectLookup` khi là `DIRECT_TOOL`, `AgentLoop` khi là `SINGLE_AGENT`, `BriefWorkflow`, `ReplyWorkflow`, `NewEmailWorkflow`, `EventWorkflow` hoặc `OwnEventWorkflow` khi là `WORKFLOW` (theo tên), `ReviewOrchestrator` khi là `MULTI_AGENT`.
4. Kết thúc run với trạng thái, lý do và câu trả lời; lưu `RouteDecision` và các nguồn (`Evidence`) mà câu trả lời nêu, và thẻ duyệt nếu run đã viết một email hoặc chuẩn bị sự kiện.
5. Bỏ các lượt trước khi tin nhắn là một câu hỏi mới (`NEW`).

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `start()` | Xử lý một run đã lưu và trả `Result` |
| `ended()` | Trả lại kết quả của một run đã kết thúc, không chạy gì |
| `end()` | Lưu kết quả, nguồn và quyết định route trong một transaction |

### Example (Ví dụ)

Một run có thể kết thúc theo các cách sau:

| Yêu cầu | Pattern | `status` / `stopReason` |
|---|---|---|
| "What is my latest email" | `DIRECT_TOOL` | `COMPLETED` / `ANSWERED` |
| "Who sent it?" ngay sau đó | `ANSWER_FROM_CONTEXT` | `COMPLETED` / `ANSWERED` |
| "Can you do that thing again?" | `CLARIFY` | `COMPLETED` / `CLARIFICATION_ASKED` |
| "Delete all emails from Lan" | `DENY` | `COMPLETED` / `DECLINED` |
| "Find out why the budget meeting was moved" | `SINGLE_AGENT` | `COMPLETED` / `ANSWERED` |
| "Prepare my daily brief" | `WORKFLOW` | `COMPLETED` / `ANSWERED` |
| "Write to lan@example.com and say thanks" | `WORKFLOW` | `WAITING_APPROVAL` / `APPROVAL_REQUIRED` |
| "Add the Alpha meeting from Lan's email to my calendar" | `WORKFLOW` | `WAITING_APPROVAL` / `APPROVAL_REQUIRED` |
| "Analyze my inbox and calendar separately, then compare them" | `MULTI_AGENT` | `COMPLETED` / `ANSWERED` |

Hàm `source()` đổi mô tả của model thành nguồn cần đọc:

```text
analysis.requiredCapabilities()  → ["gmail"]
.getFirst().toUpperCase()        → "GMAIL"
SourceType.valueOf("GMAIL")      → SourceType.GMAIL
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RunBudgets`, `RequestAnalyzer`, `PolicyEngine`, `ContextAnswer`, `DirectLookup`, `AgentLoop`, `BriefWorkflow`, `ReplyWorkflow`, `NewEmailWorkflow`, `EventWorkflow`, `OwnEventWorkflow`, `ApprovalService`, `ReviewOrchestrator`, `ModelCallRecorder`, `RunRepository`, `RouteDecisionRepository`, `EvidenceRepository`, `TransactionTemplate`.
- Called by: `ConversationService`.
- Collaborates with: `Run`, `RouteDecision`, `ModelException`, `ConversationContext`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: `ConversationService` đã nạp hội thoại và lưu run.
- Nhận dữ liệu từ: `ConversationService` (run và ngữ cảnh).
- Trả dữ liệu cho: `ConversationService`, dạng `Result(run, route)`.

## 6. Important Notes

- Business rules:
  - `CLARIFY` và `DENY` kết thúc `COMPLETED`, vì app đã xử lý xong yêu cầu.
  - `DIRECT_TOOL` kết thúc theo `Outcome` của `DirectLookup`, ví dụ `ANSWERED` hoặc `NOT_FOUND`.
  - `SINGLE_AGENT` kết thúc theo `Outcome` của `AgentLoop`, ví dụ `ANSWERED`, `STEP_LIMIT` hoặc `NO_PROGRESS`.
  - `WORKFLOW` kết thúc theo `Outcome` của `BriefWorkflow`, ví dụ `ANSWERED`, `SOURCE_MISSING` hoặc `STAGE_FAILED`.
  - `MULTI_AGENT` kết thúc theo `Outcome` của `ReviewOrchestrator`, ví dụ `ANSWERED`, `WORKER_FAILED` hoặc `NOT_COMPARED`. Chỉ pattern này được dùng 100.000 token.
  - Model lỗi thì `FAILED` / `MODEL_FAILED`; hết thời gian thì `LIMIT_REACHED` / `OUT_OF_TIME`.
  - Khi thông tin đã lưu không đủ trả lời, pattern đổi thành `SINGLE_AGENT`: agent mở lại email, và chỉ quyết định cuối được lưu.
  - `TRY_AGAIN` là các lý do dừng mà người dùng có thể gửi lại đúng tin nhắn đó.
- Design patterns: application service (điều phối, không chứa luật chọn pattern).
- Things to be careful about: hỏi `ActiveRuns` trước khi chạy, để một run không chạy hai lần. "Bây giờ" là lúc run bắt đầu, để run chạy tiếp vẫn hiểu "hôm nay" như cũ. Khi run kết thúc thì các bước đã lưu bị xóa. Gọi model nằm ngoài transaction, để không giữ kết nối database trong lúc chờ. `Result.route` là `null` khi model lỗi trước lúc chọn pattern; nếu model lỗi trong `DirectLookup` thì route vẫn được lưu.

## 7. My Understanding

`RunService` giống người điều phối: nhận yêu cầu đã ghi sổ, hỏi model yêu cầu này là gì, hỏi `PolicyEngine` nên làm gì, rồi ghi kết quả. Nó không tự hiểu yêu cầu và cũng không tự chọn pattern.
