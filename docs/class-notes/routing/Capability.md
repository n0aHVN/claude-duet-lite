# Capability

[Về mục lục](../README.md)

[Capability.java](../../../backend/src/main/java/com/claudeduet/routing/Capability.java) · `enum`

## 1. Purpose (Mục đích)

- Tồn tại để: liệt kê những gì một yêu cầu có thể cần: `GMAIL`, `CALENDAR`.
- Giải quyết: tạo một danh sách đóng, để thứ không có trong danh sách không bao giờ thành route.

## 2. Responsibilities (Trách nhiệm)

1. Giữ tên dùng trong prompt và câu trả lời (`gmail`, `calendar`).
2. Giữ mô tả cho model đọc.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `id()` | Tên trong prompt và JSON |
| `description()` | Mô tả ngắn cho model |

### Example (Ví dụ)

Prompt nhận hai dòng này từ enum:

```text
- gmail: search and read the user's emails
- calendar: search and read the user's calendar events
```

Vì vậy với câu hỏi về email, model trả về `"required_capabilities": ["gmail"]`.

## 4. Dependencies (Phụ thuộc)

- Uses: không có.
- Called by: `RequestAnalyzer`, `PolicyEngine`, `WorkflowRegistry`, `EvaluationTask`.
- Collaborates with: `RequestAnalysis.Subtask` (so sánh qua `id`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tạo prompt, kiểm tra câu trả lời và tìm worker.
- Nhận dữ liệu từ: hằng số trong code.
- Trả dữ liệu cho: các class routing.

## 6. Important Notes

- Business rules: cả hai khả năng đều chỉ là tìm và đọc.
- Design patterns: enum có dữ liệu.
- Things to be careful about: thêm một giá trị sẽ làm thay đổi prompt, nên cần đo lại chất lượng.

## 7. My Understanding

Enum này nói app có thể đọc được gì. Nó vừa dạy model các lựa chọn, vừa là danh sách để code kiểm tra model.
