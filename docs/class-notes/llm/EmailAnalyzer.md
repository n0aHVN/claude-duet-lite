# EmailAnalyzer

[Về mục lục](../README.md)

[EmailAnalyzer.java](../../../backend/src/main/java/com/claudeduet/llm/EmailAnalyzer.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: biến một email thành bản ghi đã kiểm tra.
- Giải quyết: lấy ra mức ưu tiên, tóm tắt, việc cần làm và cuộc họp từ chữ tự do.

## 2. Responsibilities (Trách nhiệm)

1. Điền prompt `email-analysis`.
2. Gọi model qua `CheckedCall`.
3. Áp dụng `EmailRules`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `analyze()` | Gọi model, trả `Outcome<EmailAnalysis>`. Có thể truyền `RunBudget` của run |
| `check()` | Kiểm tra lại câu trả lời đã lưu, không gọi model |
| `template()` | Prompt đang dùng |

### Example (Ví dụ)

```text
Vào: Email(subject = "Alpha review moved", receivedAt = 2026-12-24T08:30+07:00[Asia/Ho_Chi_Minh], …)
Prompt nhận: received_at = "2026-12-24 08:30 (Thursday)", time_zone = "Asia/Ho_Chi_Minh"
Ra:  Outcome với EmailAnalysis: priority "normal", cuộc họp 2026-12-28 lúc 10:30
```

Có thứ trong tuần thì model tính được "next Monday" là ngày nào.

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient`, `CheckedCall`, `PromptTemplate`, `OutputValidator`, `EmailRules`.
- Called by: `PromptSamples`, `EvaluationTask.EmailTask`. Chưa có run nào gọi.
- Collaborates with: `Email` (đầu vào), `EmailAnalysis` (đầu ra).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: hiện nay chỉ khi đo chất lượng, với email tự tạo.
- Nhận dữ liệu từ: file trong `evaluation/`.
- Trả dữ liệu cho: chương trình đo.

## 6. Important Notes

- Business rules: thứ trong tuần được gửi kèm ngày nhận, để model hiểu "thứ Hai tới".
- Design patterns: cùng cấu trúc với `RequestAnalyzer`.
- Things to be careful about: nội dung email là dữ liệu không tin cậy. Nó chỉ xử lý từng email một.

## 7. My Understanding

Class này đọc một email và điền phiếu tóm tắt. Phiếu chỉ được chấp nhận khi câu trích dẫn có thật trong email và các giá trị hợp lý.
