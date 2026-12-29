# Span

[Về mục lục](../README.md)

[Span.java](../../../backend/src/main/java/com/claudeduet/persistence/Span.java) · `@Entity`, bảng `span`

## 1. Purpose (Mục đích)

- Tồn tại để: ghi vết một bước của run.
- Giải quyết: xem lại được run đã làm gì mà không lưu dữ liệu riêng tư.

## 2. Responsibilities (Trách nhiệm)

1. Giữ loại bước, tên, kết quả, mã lỗi và thời gian.
2. Giữ chi tiết đã làm sạch dạng JSON.
3. Giữ quyết định `ALLOW`, `ASK` hoặc `DENY` khi bước cần cấp quyền.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getSanitizedArgs()` | Chi tiết không có nội dung riêng tư |
| `getOutcome()`, `getErrorCode()` | Kết quả của bước |
| `getDecision()` | Quyết định quyền của một span `TOOL`; các span khác là `null` |

### Example (Ví dụ)

Các span của "What is my latest email":

| type | name | decision | outcome | duration_ms |
|---|---|---|---|---:|
| `MODEL_CALL` | `request-analysis` | `null` | `VALID` | 1782 |
| `MODEL_CALL` | `lookup-arguments` | `null` | `VALID` | 585 |
| `TOOL` | `gmail_search_messages` | `ALLOW` | `OK` | 1458 |
| `MODEL_CALL` | `lookup-answer` | `null` | `VALID` | 826 |

## 4. Dependencies (Phụ thuộc)

- Uses: JPA, kiểu JSON của Hibernate.
- Called by: `ModelCallRecorder` (`MODEL_CALL`), `AuditTrail` (`TOOL`, `AGENT`), `SkillSession` (`SKILL`).
- Collaborates with: `SpanRepository`, `Run`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: sau mỗi bước của run.
- Nhận dữ liệu từ: class thực hiện bước đó.
- Trả dữ liệu cho: hiện chỉ có test đọc; sau này là màn hình xem run.

## 6. Important Notes

- Business rules: không bao giờ chứa khóa, chữ của email hoặc chữ của lịch.
- Design patterns: nhật ký chỉ ghi thêm (append-only audit log).
- Things to be careful about: class không tự làm sạch dữ liệu; người tạo span phải làm. `decision` chỉ có ở span gọi tool (`ALLOW` hoặc `DENY`, do `AuditTrail` ghi); các span khác để trống.

## 7. My Understanding

Mỗi span là một dòng nhật ký: làm gì, kết quả, mất bao lâu. Nó cố ý nói về bước, không nói về nội dung.
