# EmailAnalysis

[Về mục lục](../README.md)

[EmailAnalysis.java](../../../backend/src/main/java/com/claudeduet/llm/EmailAnalysis.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa những gì model tìm thấy trong một email.
- Giải quyết: cho code kiểu dữ liệu rõ ràng thay vì JSON thô.

## 2. Responsibilities (Trách nhiệm)

1. Giữ trích dẫn, trạng thái, lý do, ưu tiên, tóm tắt, hành động.
2. Giữ thông tin cuộc họp trong record con `Meeting`.
3. Định nghĩa `UNKNOWN` cho giá trị thiếu.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `evidenceQuote()` | Câu trích nguyên văn làm bằng chứng |
| `status()` | `ok` hoặc `cannot_extract` |
| `meeting()` | Cuộc họp; `announced` cho biết email có báo họp không |

## 4. Dependencies (Phụ thuộc)

- Uses: Jackson (snake_case).
- Called by: `EmailAnalyzer`, `EmailRules`, `PromptSamples`, `EvaluationTask`.
- Collaborates with: `OutputValidator` (tạo ra nó).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: câu trả lời đã đúng schema.
- Nhận dữ liệu từ: JSON của model.
- Trả dữ liệu cho: `EmailRules`, rồi chương trình đo.

## 6. Important Notes

- Business rules: không biết thì ghi `unknown`, không đoán.
- Design patterns: DTO bất biến.
- Things to be careful about: giá trị thiếu là chuỗi `"unknown"`, không phải `null`. Ngày và giờ vẫn là chuỗi.

## 7. My Understanding

Đây là phiếu kết quả sau khi đọc email. Điểm quan trọng nhất là nó có chỗ để nói "không biết" thay vì buộc model phải bịa.
