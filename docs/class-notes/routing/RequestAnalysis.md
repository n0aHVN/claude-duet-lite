# RequestAnalysis

[Về mục lục](../README.md)

[RequestAnalysis.java](../../../backend/src/main/java/com/claudeduet/routing/RequestAnalysis.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa mô tả của model về một yêu cầu.
- Giải quyết: cho code một kiểu dữ liệu rõ ràng thay vì JSON thô.

## 2. Responsibilities (Trách nhiệm)

1. Giữ intent, khả năng cần dùng, subtask, workflow, confidence, câu hỏi và pattern được đề xuất.
2. Định nghĩa `Intent` và `Subtask`.
3. Định nghĩa `NONE` cho giá trị "không có".

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `intent()` | Loại yêu cầu, ví dụ `DAILY_BRIEF`, `NOT_SUPPORTED`, `UNCLEAR` |
| `subtasks()` | Các việc nhỏ; `independent` nghĩa là không cần kết quả của việc khác |
| `recommendedPattern()` | Pattern model đề xuất, chỉ để ghi lại |
| `confidence()` | Mức tự tin của model, 0 đến 1 |

## 4. Dependencies (Phụ thuộc)

- Uses: `RoutePattern`, Jackson (tên trường dạng snake_case).
- Called by: `RequestAnalyzer`, `PolicyEngine`, `RunService`, `EvaluationTask`.
- Collaborates with: `OutputValidator` (tạo ra nó từ JSON).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: câu trả lời của model đã đúng schema.
- Nhận dữ liệu từ: JSON của model.
- Trả dữ liệu cho: `PolicyEngine`.

## 6. Important Notes

- Business rules: không chứa luật; luật nằm ở `RequestAnalyzer.check`.
- Design patterns: DTO bất biến.
- Things to be careful about: "không có" là chuỗi `"none"`, không phải `null`. Đổi trường ở đây thì phải đổi `schema.json` của prompt.

## 7. My Understanding

Đây là tờ phiếu mà model điền. Nó là đầu vào để code xem xét, không phải mệnh lệnh cho code.
