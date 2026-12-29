# Email

[Về mục lục](../README.md)

[Email.java](../../../backend/src/main/java/com/claudeduet/llm/Email.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa đúng những phần của email mà model được xem.
- Giải quyết: giới hạn dữ liệu gửi ra ngoài.

## 2. Responsibilities (Trách nhiệm)

1. Giữ người gửi, tiêu đề, nội dung và thời điểm nhận.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `from()`, `subject()`, `body()` | Nội dung |
| `receivedAt()` | Thời điểm nhận, theo múi giờ của người dùng |

### Example (Ví dụ)

```text
Email(from       = "Lan Tran <lan@example.com>",
      subject    = "Alpha review moved",
      body       = "The Alpha review on Monday 28 December cannot start at 09:00. We start at 10:30 instead.",
      receivedAt = 2026-12-24T08:30+07:00[Asia/Ho_Chi_Minh])
```

## 4. Dependencies (Phụ thuộc)

- Uses: `ZonedDateTime`.
- Called by: `EmailAnalyzer`, `EmailRules`, `PromptSamples`, `EvaluationTask`.
- Collaborates with: `EmailAnalysis`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước khi phân tích email.
- Nhận dữ liệu từ: file mẫu trong `evaluation/`.
- Trả dữ liệu cho: `EmailAnalyzer`.

## 6. Important Notes

- Business rules: không có.
- Design patterns: DTO bất biến.
- Things to be careful about: record tự sinh `toString()` có chứa nội dung email, nên đừng log nó. Chưa có code đổi `EvidenceRecord` của Gmail thành `Email`.

## 7. My Understanding

Đây là bản rút gọn của một email, chỉ gồm những gì model cần. Múi giờ quan trọng vì "3 giờ chiều mai" phụ thuộc vào nó.
