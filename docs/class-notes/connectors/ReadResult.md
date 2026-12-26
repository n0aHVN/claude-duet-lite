# ReadResult

[Về mục lục](../README.md)

[ReadResult.java](../../../backend/src/main/java/com/claudeduet/connectors/ReadResult.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa kết quả của một lần đọc.
- Giải quyết: phân biệt "đã đọc và không có gì" với "không đọc được".

## 2. Responsibilities (Trách nhiệm)

1. Giữ trạng thái `OK` hoặc `EMPTY`.
2. Giữ danh sách `EvidenceRecord`.
3. Cho biết còn kết quả bị cắt hay không.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `of()` | Tạo kết quả và tự suy ra trạng thái |
| `moreAvailable()` | Đúng khi còn mục chưa trả về |

### Example (Ví dụ)

```json
{ "status": "OK", "records": [ { "source_id": "gmail:18f2a", "…": "…" } ], "more_available": false }
```

Đọc được nhưng không có gì khớp:

```json
{ "status": "EMPTY", "records": [], "more_available": false }
```

## 4. Dependencies (Phụ thuộc)

- Uses: `EvidenceRecord`, Jackson (snake_case).
- Called by: `GmailConnector`, `CalendarConnector`.
- Collaborates with: `ConnectorException` (đường báo lỗi riêng).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: connector đọc xong.
- Nhận dữ liệu từ: connector.
- Trả dữ liệu cho: bên gọi connector; sau này là tool MCP.

## 6. Important Notes

- Business rules: thất bại luôn là exception, không bao giờ là `EMPTY`. Nhờ vậy app không nói "bạn không có cuộc họp" khi thật ra Google lỗi.
- Design patterns: DTO bất biến, static factory.
- Things to be careful about: hãy tạo bằng `of()`; constructor của record cho phép tạo trạng thái mâu thuẫn. Kiểm tra `moreAvailable` trước khi nói "chỉ có chừng này".

## 7. My Understanding

Đây là phong bì kết quả của một lần đọc. Giá trị lớn nhất của nó là `EMPTY` luôn có nghĩa thật sự là "đã xem và không có".
