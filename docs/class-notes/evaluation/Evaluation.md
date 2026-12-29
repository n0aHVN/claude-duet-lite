# Evaluation

[Về mục lục](../README.md)

[Evaluation.java](../../../backend/src/main/java/com/claudeduet/evaluation/Evaluation.java) · chương trình có `main`, cài đặt `EvaluationRun`

## 1. Purpose (Mục đích)

- Tồn tại để: chạy bộ câu hỏi có nhãn với model thật và làm báo cáo.
- Giải quyết: chất lượng cần số đo, không dựa vào cảm giác.

## 2. Responsibilities (Trách nhiệm)

1. Khởi động một Spring context nhỏ, không có web và database.
2. Gọi model cho các case và lưu câu trả lời.
3. Chấm câu trả lời đã lưu và ghi `report.md`.
4. Cung cấp phần khởi động chung cho `AttackEvaluation`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `main()` | Điểm vào |
| `start()` | Đọc tham số, tạo context, đo rồi báo cáo |
| `measure()` | Gọi model cho mọi case hoặc chỉ case còn thiếu |
| `report()` | Chấm và ghi báo cáo, không gọi model |
| `runName()` | Lấy và kiểm tra tên của lần chạy |

### Example (Ví dụ)

| Tham số | `runName()` | Kết quả lưu ở |
|---|---|---|
| không có | `""` | `evaluation/baseline/` |
| `solar continue` | `solar` | `evaluation/baseline-solar/`, chỉ hỏi các case chưa đo |
| `solar grade` | `solar` | như trên, không gọi model |
| `../x` | lỗi | `Give at most one run name, with a-z, 0-9 and - only: [../x]` |

## 4. Dependencies (Phụ thuộc)

- Uses: `CaseSet`, `EvaluationTask`, `SavedAnswers`, `EvaluationReport`, `OpenRouterClient`.
- Called by: người chạy, từ dòng lệnh; `AttackEvaluation` dùng `start()`.
- Collaborates with: thư mục `evaluation/`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đo prompt hoặc so sánh model, ngoài luồng của app.
- Nhận dữ liệu từ: `evaluation/cases/*.json`.
- Trả dữ liệu cho: `answers.json` và `report.md` trong thư mục `baseline` hoặc `baseline-<tên>`.

## 6. Important Notes

- Business rules: tham số `continue` chỉ hỏi case còn thiếu; `grade` không gọi model; từ khác là tên lần chạy.
- Design patterns: Template cho khởi động (`start` nhận một hàm tạo chương trình).
- Things to be careful about: chạy không có tham số sẽ gọi model cho mọi case và có thể tốn tiền. Phải chạy từ thư mục `backend`, vì đường dẫn là `../evaluation`. Tên lần chạy bị giới hạn ký tự để không trỏ ra thư mục khác.

## 7. My Understanding

Đây là kỳ thi cho model: phát đề, thu bài, rồi chấm. Thu bài và chấm bài tách nhau, nên có thể chấm lại mà không phải thi lại.
