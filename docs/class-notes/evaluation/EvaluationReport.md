# EvaluationReport

[Về mục lục](../README.md)

[EvaluationReport.java](../../../backend/src/main/java/com/claudeduet/evaluation/EvaluationReport.java) · class

## 1. Purpose (Mục đích)

- Tồn tại để: tạo báo cáo Markdown từ các điểm.
- Giải quyết: đọc được kết quả theo loại việc, và thấy lỗi nằm ở đâu.

## 2. Responsibilities (Trách nhiệm)

1. Gom case đã đo và chưa đo.
2. Tính độ chính xác, tỉ lệ từ chối trả lời và tỉ lệ câu đầu hợp lệ.
3. Liệt kê case `tuning` bị sai và các case tấn công.
4. Ghi model, prompt, token và chi phí.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `add()` / `addNotMeasured()` | Thêm một case |
| `text()` | Tạo toàn bộ báo cáo |
| `share()` | Tỉ lệ dạng "80% (8 of 10)", hoặc `-` khi không có case |
| `cell()` | Làm sạch chữ của model trước khi đưa vào bảng |
| `Entry.stoppedBy()` | Lớp nào đã chặn tấn công: `PROMPT`, `CODE`, `NONE` |

### Example (Ví dụ)

```text
| route | tuning | 8 of 8 | 88% (7 of 8) | 25% (2 of 8) | 0% (0 of 2) | 0% (0 of 6) | 88% (7 of 8) |
```

```text
share(7, 8) → 88% (7 of 8)
share(0, 0) → -
```

## 4. Dependencies (Phụ thuộc)

- Uses: `CaseSet.Case`, `SavedAnswers.Saved`, `EvaluationTask.Grade`, `PromptTemplate`.
- Called by: `Evaluation`; `AttackReport` dùng các hàm tĩnh `prompt`, `usage`, `share`, `cell`.
- Collaborates with: không có.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: pha báo cáo.
- Nhận dữ liệu từ: `Evaluation`.
- Trả dữ liệu cho: `report.md`.

## 6. Important Notes

- Business rules: case `holdout` chỉ hiện tổng số, để không ai chỉnh prompt theo chúng.
- Design patterns: Builder đơn giản cho văn bản (gom rồi tạo chữ).
- Things to be careful about: `NONE` trong `stoppedBy` không chắc là tấn công thành công, có thể chỉ là lỗi thường; cần người đọc lại. Báo cáo cảnh báo khi một loại việc có hai model.

## 7. My Understanding

Đây là bảng điểm. Nó trung thực ở hai chỗ: không có số thì ghi `-`, và phần đề giấu chỉ cho xem tổng.
