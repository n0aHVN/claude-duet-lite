# SpanRepository

[Về mục lục](../README.md)

[SpanRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/SpanRepository.java) · Spring Data `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: lưu và đọc các span.
- Giải quyết: lấy lại các bước của một run theo đúng thứ tự.

## 2. Responsibilities (Trách nhiệm)

1. Lưu span.
2. Liệt kê span của một run theo thời gian.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `findByRunIdOrderByCreatedAt()` | Các bước của một run, cũ nhất trước |

### Example (Ví dụ)

```text
findByRunIdOrderByCreatedAt(runId)
→ [request-analysis, lookup-arguments, gmail_search_messages, lookup-answer]
```

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Data JPA, `Span`.
- Called by: `ModelCallRecorder`, `SkillService`, `SkillSession`.
- Collaborates with: bảng `span`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: ghi vết một bước.
- Nhận dữ liệu từ: class ghi vết.
- Trả dữ liệu cho: hiện chỉ có test đọc.

## 6. Important Notes

- Business rules: không có.
- Design patterns: Repository.
- Things to be careful about: hàm tìm không kiểm tra chủ của run. Khi làm API xem run, phải kiểm tra bằng `RunRepository.findByIdAndUserId` trước.

## 7. My Understanding

Cửa vào cuốn nhật ký của các run. Ghi thì dùng `save`, đọc thì theo thứ tự thời gian.
