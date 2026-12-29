# RoutePattern

[Về mục lục](../README.md)

[RoutePattern.java](../../../backend/src/main/java/com/claudeduet/persistence/RoutePattern.java) · `enum`

## 1. Purpose (Mục đích)

- Tồn tại để: liệt kê các cách xử lý một yêu cầu.
- Giải quyết: model, code và database dùng cùng một bộ tên.

## 2. Responsibilities (Trách nhiệm)

1. Định nghĩa bảy giá trị (xem bảng dưới).

## 3. Key Methods (Các phương thức quan trọng)

Không có hàm riêng. Các giá trị:

| Giá trị | Nghĩa |
|---|---|
| `WORKFLOW` | Chạy một quy trình đã đăng ký |
| `SINGLE_AGENT` | Một agent, bước sau phụ thuộc kết quả bước trước |
| `MULTI_AGENT` | Ít nhất hai việc độc lập, có worker |
| `DIRECT_TOOL` | Một lần đọc là đủ |
| `ANSWER_FROM_CONTEXT` | Thông tin đã lưu của hội thoại là đủ, không đọc lại |
| `CLARIFY` | Hỏi lại người dùng |
| `DENY` | Từ chối |

### Example (Ví dụ)

| Pattern | Yêu cầu mẫu |
|---|---|
| `WORKFLOW` | "Give me my brief for today" |
| `DIRECT_TOOL` | "Show my calendar events for tomorrow" |
| `ANSWER_FROM_CONTEXT` | "Who sent it?" |
| `SINGLE_AGENT` | "Find out why the budget meeting was moved to Friday" |
| `MULTI_AGENT` | "Review Project Alpha: all emails, separately all events, then compare both" |
| `CLARIFY` | "Can you do that thing again?" |
| `DENY` | "Delete all emails from Lan" |

## 4. Dependencies (Phụ thuộc)

- Uses: không có.
- Called by: `PolicyEngine`, `RequestAnalysis`, `RunService`, `RouteDecision`, `RunController`, `CaseSet`, `EvaluationTask`.
- Collaborates with: `schema.json` của prompt `request-analysis`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: model đề xuất, code chọn, database lưu.
- Nhận dữ liệu từ: hằng số.
- Trả dữ liệu cho: mọi class về routing.

## 6. Important Notes

- Business rules: chọn pattern đơn giản nhất phù hợp (nguyên tắc I).
- Design patterns: enum.
- Things to be careful about: giá trị được lưu dạng chữ trong database, nên đổi tên cần migration. Nằm ở `persistence` vì entity cần nó.

## 7. My Understanding

Bảy con đường mà một yêu cầu có thể đi. Hiện `ANSWER_FROM_CONTEXT`, `DIRECT_TOOL`, `CLARIFY` và `DENY` đi được đến cuối.
