# EvaluationRun

[Về mục lục](../README.md)

[EvaluationRun.java](../../../backend/src/main/java/com/claudeduet/evaluation/EvaluationRun.java) · `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: định nghĩa hai pha của một lần đo: hỏi model, rồi báo cáo.
- Giải quyết: hai chương trình đo dùng chung phần khởi động.

## 2. Responsibilities (Trách nhiệm)

1. Định nghĩa pha đo và pha báo cáo.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `measure()` | Gọi model và lưu sau mỗi lần |
| `report()` | Làm báo cáo từ câu trả lời đã lưu |

## 4. Dependencies (Phụ thuộc)

- Uses: không có.
- Called by: `Evaluation.start()`.
- Collaborates with: `Evaluation`, `AttackEvaluation` (hai cài đặt).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: chạy một chương trình đo.
- Nhận dữ liệu từ: tham số dòng lệnh.
- Trả dữ liệu cho: `start()`, là chữ của báo cáo.

## 6. Important Notes

- Business rules: `report()` không được gọi model.
- Design patterns: Strategy.
- Things to be careful about: giữ hai pha tách nhau; đó là điều làm báo cáo lặp lại được.

## 7. My Understanding

Một hợp đồng nhỏ: đo trước, báo cáo sau. Ai làm đúng hai việc này thì chạy được bằng `Evaluation.start()`.
