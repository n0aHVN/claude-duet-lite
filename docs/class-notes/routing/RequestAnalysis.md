# RequestAnalysis

[Về mục lục](../README.md)

[RequestAnalysis.java](../../../backend/src/main/java/com/claudeduet/routing/RequestAnalysis.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa mô tả của model về một yêu cầu.
- Giải quyết: cho code một kiểu dữ liệu rõ ràng thay vì JSON thô.

## 2. Responsibilities (Trách nhiệm)

1. Giữ quan hệ với hội thoại, intent, khả năng cần dùng, subtask, workflow, confidence, câu hỏi và pattern được đề xuất.
2. Định nghĩa `Relation`, `Detail`, `Intent` và `Subtask`.
3. Định nghĩa `NONE` cho giá trị "không có".

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `relation()` | `NEW`, `ANSWER` hoặc `FOLLOW_UP` |
| `refersTo()`, `details()` | Email hay sự kiện nào đã biết, và hỏi gì về nó |
| `vagueReference()` | Tin nhắn chỉ trỏ chung chung, như "that email" |
| `presentState()` | Hỏi về hiện tại, nên phải đọc lại |
| `sourceClear()` | Tin nhắn có cho biết tìm ở đâu không |
| `named()` | Các mục đã biết mà tin nhắn nói tới |
| `intent()` | Loại yêu cầu, ví dụ `DAILY_BRIEF`, `EMAIL_REPLY`, `NEW_EMAIL`, `EMAIL_EVENT`, `OWN_EVENT`, `NOT_SUPPORTED`, `UNCLEAR` |
| `subtasks()` | Các việc nhỏ; `independent` nghĩa là không cần kết quả của việc khác |
| `recommendedPattern()` | Pattern model đề xuất, chỉ để ghi lại |
| `confidence()` | Mức tự tin của model, 0 đến 1 |

### Example (Ví dụ)

JSON của model và giá trị tương ứng trong Java:

| JSON | Java |
|---|---|
| `"intent": "LOOKUP"` | `intent()` → `Intent.LOOKUP` |
| `"required_capabilities": ["gmail"]` | `requiredCapabilities()` → `["gmail"]` |
| `"known_workflow": "none"` | `knownWorkflow()` → `"none"` |
| `"recommended_pattern": "DIRECT_TOOL"` | `recommendedPattern()` → `RoutePattern.DIRECT_TOOL` |
| `"confidence": 0.95` | `confidence()` → `0.95` |

`named()` khi câu trả lời trước nêu hai email `S1` và `S2`, còn model chọn `["S1"]`:

| Tin nhắn | `vagueReference()` | `named()` |
|---|---|---|
| "When was the email from Lan sent?" | `false` | `S1` |
| "When was that email sent?" | `true` | `S1`, `S2`, nên `PolicyEngine` hỏi lại |

Với yêu cầu có hai việc độc lập:

```json
"subtasks": [
  { "name": "Read all emails about Alpha", "capability": "gmail", "independent": true },
  { "name": "Read all events about Alpha", "capability": "calendar", "independent": true }
]
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RoutePattern`, Jackson (tên trường dạng snake_case).
- Called by: `RequestAnalyzer`, `PolicyEngine`, `RunService`, `EvaluationTask`.
- Collaborates with: `OutputValidator` (tạo ra nó từ JSON).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: câu trả lời của model đã đúng schema.
- Nhận dữ liệu từ: JSON của model.
- Trả dữ liệu cho: `PolicyEngine`.

## 6. Important Notes

- Business rules: luật kiểm tra nằm ở `RequestAnalyzer.check`. Riêng `named()` không tin lựa chọn của model khi tin nhắn chỉ trỏ chung chung.
- Design patterns: DTO bất biến.
- Things to be careful about: "không có" là chuỗi `"none"`, không phải `null`. Đổi trường ở đây thì phải đổi `schema.json` của prompt.

## 7. My Understanding

Đây là tờ phiếu mà model điền. Nó là đầu vào để code xem xét, không phải mệnh lệnh cho code.
