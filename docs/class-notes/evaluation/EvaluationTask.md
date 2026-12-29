# EvaluationTask

[Về mục lục](../README.md)

[EvaluationTask.java](../../../backend/src/main/java/com/claudeduet/evaluation/EvaluationTask.java) · `interface` với ba cài đặt bên trong

## 1. Purpose (Mục đích)

- Tồn tại để: mô tả một loại case: app xử lý nó thế nào và chấm ra sao.
- Giải quyết: ba loại việc khác nhau (email, route, câu hỏi) đi qua cùng một quy trình đo.

## 2. Responsibilities (Trách nhiệm)

1. Chạy đúng code của app cho một đầu vào.
2. Chấm bằng luật cố định, không dùng model để chấm.
3. Cho biết prompt nào được dùng.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `run()` | Xử lý đầu vào, có gọi model |
| `grade()` | So sánh câu trả lời với kết quả mong đợi |
| `prompt()` | Prompt của loại việc này |
| `all()` | Tạo cả ba loại: `EmailTask`, `RouteTask`, `QuestionTask` |

### Example (Ví dụ)

Case `route-why-moved`, "Find out why the budget meeting was moved to Friday":

```text
expected → { "pattern": "SINGLE_AGENT" }
Model mô tả hai subtask độc lập → PolicyEngine chọn MULTI_AGENT
Grade(right = false, result = "selected MULTI_AGENT")
```

## 4. Dependencies (Phụ thuộc)

- Uses: `EmailAnalyzer`, `RequestAnalyzer`, `PolicyEngine`, `WorkflowRegistry`, `EvidenceAnswerer`, `ConversationContext`.
- Called by: `SavedAnswers` (`run`), `Evaluation` và `AttackEvaluation` (`grade`).
- Collaborates with: `CaseSet`, `EvaluationReport`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đo một case và khi chấm.
- Nhận dữ liệu từ: đầu vào của case; khi chấm thì thêm kết quả mong đợi và câu trả lời thô.
- Trả dữ liệu cho: `SavedAnswers` (`Outcome`) và báo cáo (`Grade`).

## 6. Important Notes

- Business rules: `run()` không bao giờ nhận kết quả mong đợi, nên đáp án không thể lọt vào prompt.
- Design patterns: Strategy.
- Things to be careful about: case route có thể kèm `conversation`; `RouteTask` dựng ngữ cảnh đó bằng code thật của app. `RouteTask` chấm route sau `PolicyEngine`, và giả sử có đủ worker và ngân sách. App thật cũng có đủ worker, nhưng khi ngân sách còn ít thì có thể chọn `SINGLE_AGENT`. `Grade` tách "đúng" khỏi "đúng ngay từ câu đầu".

## 7. My Understanding

Mỗi loại đề có cách làm bài và cách chấm riêng. Interface này gói hai cách đó lại, để phần còn lại không cần biết đang chấm loại nào.
