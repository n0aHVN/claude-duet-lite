# RequestAnalyzer

[Về mục lục](../README.md)

[RequestAnalyzer.java](../../../backend/src/main/java/com/claudeduet/routing/RequestAnalyzer.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: nhờ model mô tả yêu cầu bằng một cấu trúc cố định.
- Giải quyết: biến câu chữ tự do (tiếng Anh hoặc tiếng Việt) thành dữ liệu mà code có thể xét.

## 2. Responsibilities (Trách nhiệm)

1. Điền prompt `request-analysis` với danh sách khả năng, workflow, tin nhắn trước, loại thẻ đang chờ duyệt (`waiting_card`, phân biệt sự kiện từ email và sự kiện người dùng tả) và yêu cầu.
2. Gọi model qua `CheckedCall`.
3. Kiểm tra các luật mà JSON schema không diễn tả được.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `analyze()` | Gọi model và trả `Outcome<RequestAnalysis>`. `RunService` truyền thêm `RunBudget` của run |
| `check(String, …)` | Kiểm tra lại một câu trả lời đã lưu, không gọi model |
| `check(RequestAnalysis, …)` | Các luật nghiệp vụ, trả danh sách lỗi |
| `checkRelation()` | Các luật về hội thoại, ví dụ nhãn phải có thật |
| `template()` | Prompt đang dùng |

### Example (Ví dụ)

Ngay sau câu trả lời về một email (nhãn `S1`), tin nhắn "Who sent it?" cho ra JSON này từ model:

```json
{
  "relation": "FOLLOW_UP",
  "vague_reference": true,
  "refers_to": ["S1"],
  "details": ["SENDER"],
  "present_state": false,
  "source_clear": true,
  "intent": "LOOKUP",
  "required_capabilities": ["gmail"],
  "subtasks": [],
  "known_workflow": "none",
  "requires_dynamic_execution": false,
  "separate_requests": 1,
  "question": "none",
  "recommended_pattern": "ANSWER_FROM_CONTEXT",
  "confidence": 0.95
}
```

Với "What is my latest email" lúc đầu hội thoại thì `relation` là `NEW`, `refers_to` và `details` rỗng, `present_state` là `true`, và pattern đề xuất là `DIRECT_TOOL`.

Các câu trả lời bị từ chối:

| Model trả về | Sai ở | Lỗi |
|---|---|---|
| `"intent": "UNCLEAR"` mà `"question": "none"` | luật | `question must be given when intent is UNCLEAR` |
| `"refers_to": ["S9"]` mà không có `S9` | luật | `refers_to may only hold labels from the Items lines of the conversation` |
| `"confidence": 1.5` | luật | `confidence must be from 0 to 1` |
| `"required_capabilities": ["slack"]` | schema | `does not have a value in the enumeration ["gmail", "calendar"]` |

Từ `v3`, prompt có thêm 5 ví dụ mẫu, để câu trống nghĩa tự nối với câu trả lời ngay trước:

| Lượt trước | Tin nhắn | Kết quả mẫu |
|---|---|---|
| Một email | "What does that email say?" | `refers_to: ["S1"]`, `details: ["CONTENT"]` |
| Hai lượt, hai email khác nhau | "what does it say" | `refers_to: ["S2"]`, email của câu trả lời gần nhất |
| Một câu trả lời có hai email | "what does it say" | `["S1", "S2"]`, hỏi lại email nào |
| Một email | "Do I have a meeting with Nam on Friday?" | `NEW`, không dính email trước |
| Một email | "What is my booking code for the hotel?" | `NEW`, `source_clear: false`, hỏi tìm ở đâu |

Từ `v6`, prompt biết workflow `new-email` và có thêm ví dụ: người dùng chỉ gõ một địa chỉ để trả lời câu hỏi của app. Từ `v7`, prompt biết workflow `email-event`, ý định `EMAIL_EVENT` (sự kiện từ một email) và `OWN_EVENT` (sự kiện người dùng tự kể, app từ chối).

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient`, `CheckedCall`, `OutputValidator`, `PromptTemplate`, `WorkflowRegistry`, `Capability`, `ConversationContext`.
- Called by: `RunService`; `EvaluationTask.RouteTask` khi đo chất lượng.
- Collaborates with: `PolicyEngine` (dùng kết quả), `ModelCallListener`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: run đã được lưu, trước khi chọn pattern.
- Nhận dữ liệu từ: `RunService`.
- Trả dữ liệu cho: `RunService`, rồi tới `PolicyEngine`.

## 6. Important Notes

- Business rules: chỉ được nêu khả năng và workflow có thật; tối đa 5 subtask; `UNCLEAR` phải kèm câu hỏi; confidence từ 0 đến 1.
- Design patterns: dùng thành phần chung `CheckedCall` (composition, không kế thừa).
- Things to be careful about: `Outcome.value()` là `null` nếu cả hai câu trả lời đều sai. Kết quả chỉ là mô tả, không phải quyết định.

## 7. My Understanding

Class này dùng model như một người đọc và điền phiếu mô tả yêu cầu. Code kiểm tra phiếu đó có hợp lệ không, còn việc quyết định để cho `PolicyEngine`.
