# PolicyEngine

[Về mục lục](../README.md)

[PolicyEngine.java](../../../backend/src/main/java/com/claudeduet/routing/PolicyEngine.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: chọn pattern xử lý bằng luật cố định, không dùng model.
- Giải quyết: model có thể sai hoặc bị thao túng, nên code phải là bên quyết định.

## 2. Responsibilities (Trách nhiệm)

1. Từ chối yêu cầu mà app không bao giờ làm.
2. Hỏi lại khi yêu cầu chưa rõ, gồm nhiều yêu cầu, confidence dưới 0.7, không rõ nguồn, hoặc có nhiều mục cùng khớp.
3. Chọn pattern đơn giản nhất phù hợp.
4. Ghi lý do do code viết.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `select()` | Chạy các luật theo thứ tự và trả `Route` |
| `doubt()` | Tìm lý do phải hỏi lại, nếu có |
| `question()` | Chọn câu hỏi: của model, hoặc câu có sẵn |
| `asksForReview()` | Nhận ra yêu cầu so sánh mới dù câu trả lời trước đã nhắc tới cùng email hoặc sự kiện |
| `areSaved()` | Kiểm tra mọi chi tiết được hỏi đã lưu sẵn chưa |
| `whichOne()` | Câu hỏi nêu tên các mục cùng khớp |
| `withoutContext()` | Route mới khi thông tin đã lưu không đủ trả lời |
| `hasWorker()` | Kiểm tra subtask có worker thật không |
| `isSingleRead()` | Kiểm tra chỉ cần đọc một nguồn một lần |

### Example (Ví dụ)

Cùng là đề xuất `DIRECT_TOOL` của model, nhưng code chọn khác nhau tùy mô tả:

| Mô tả của model | `selected` | `reason` |
|---|---|---|
| 1 nguồn, confidence 0.95 | `DIRECT_TOOL` | One read of one source is enough |
| 1 nguồn, confidence 0.5 | `CLARIFY` | Confidence 0.5 is below 0.7 |
| `NOT_SUPPORTED` | `DENY` | The app never does what is asked for |
| `OWN_EVENT` | `DENY` | An event can only come from an email |
| `known_workflow` là `daily-brief` | `WORKFLOW` | The registered workflow daily-brief does this |
| 2 nguồn, không có subtask độc lập | `SINGLE_AGENT` | No workflow does this and one read is not enough |
| 2 subtask độc lập, một cho email và một cho lịch | `MULTI_AGENT` | 2 independent subtasks, with workers and budget available |
| 2 subtask độc lập nhưng đều về email | `SINGLE_AGENT` | …; not multi-agent, because all parts are about one source |
| `requires_dynamic_execution` là `true` | `SINGLE_AGENT` | The next step depends on what is found |

Khi tin nhắn nói tới một email đã biết:

| Tin nhắn | `selected` | `reason` |
|---|---|---|
| "Who sent it?" | `ANSWER_FROM_CONTEXT` | The saved details answer this |
| "What does it say?" | `SINGLE_AGENT` | An email or event of this conversation has to be read again |
| "Is there a newer one?" | `DIRECT_TOOL` | One read of one source is enough |
| "Review Alpha: my emails, separately my calendar, and compare", đã có báo cáo trước | `MULTI_AGENT` | 2 independent subtasks, with workers and budget available |
| "When was that email sent?", có hai email | `CLARIFY` | Several emails or events of this conversation fit |

## 4. Dependencies (Phụ thuộc)

- Uses: `WorkflowRegistry`, `RequestAnalysis`, `RoutePattern`, `Capability`, `KnownItem`.
- Called by: `RunService`; `EvaluationTask.RouteTask`.
- Collaborates with: `RouteDecision` (nơi lưu kết quả).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đã có mô tả của model, hoặc biết là model không mô tả được.
- Nhận dữ liệu từ: `RunService` (`analysis`, các mục đã biết và `Resources`).
- Trả dữ liệu cho: `RunService`, dạng `Route`.

## 6. Important Notes

- Business rules, theo thứ tự:
  1. Không có mô tả hợp lệ → `CLARIFY`
  2. `NOT_SUPPORTED`, gồm cả dời, sửa hoặc xóa sự kiện → `DENY`
  3. Có nghi ngờ → `CLARIFY`
  4. `NEW_EMAIL` → workflow `new-email`, không cần nguồn; `EMAIL_REPLY` → workflow `email-reply` và `EMAIL_EVENT` → workflow `email-event`, workflow tự tìm email; `OWN_EVENT` → workflow `own-event`, không cần nguồn
  5. Trỏ chung chung mà nhiều mục khớp → `CLARIFY`
  6. Nói tới mục đã biết, không hỏi về hiện tại, và không phải yêu cầu so sánh mới (`asksForReview()`) → `ANSWER_FROM_CONTEXT` nếu mọi chi tiết đã lưu, không thì `SINGLE_AGENT`
  7. Có workflow đã đăng ký → `WORKFLOW`
  8. Từ 2 subtask độc lập thuộc hai nguồn khác nhau, đủ worker và ngân sách → `MULTI_AGENT`
  9. Một lần đọc một nguồn → `DIRECT_TOOL`
  10. Còn lại → `SINGLE_AGENT`
- Design patterns: rule engine đơn giản; hàm `select` không có tác dụng phụ nên dễ test.
- Things to be careful about: thứ tự luật là một phần của an toàn. Phép so sánh viết `!(confidence >= 0.7)` để `NaN` cũng bị coi là nghi ngờ. `Resources` do code điền, không lấy từ yêu cầu hay model: có worker cho Gmail và Calendar, và ngân sách do `RunBudgets.hasRoomForReview()` tính.

## 7. My Understanding

Đây là nơi thể hiện rõ nhất nguyên tắc "LLM proposes, backend decides". Nó xét các luật theo thứ tự từ an toàn đến đơn giản, và chỉ ghi lại đề xuất của model chứ không làm theo.
