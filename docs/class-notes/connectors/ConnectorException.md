# ConnectorException

[Về mục lục](../README.md)

[ConnectorException.java](../../../backend/src/main/java/com/claudeduet/connectors/ConnectorException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo một lần đọc thất bại, với mã lỗi ổn định.
- Giải quyết: người dùng và model đọc được thông báo mà không lộ dữ liệu.

## 2. Responsibilities (Trách nhiệm)

1. Giữ mã: `INVALID_TOOL`, `INVALID_ARGUMENTS`, `PERMISSION_DENIED`, `NOT_FOUND`, `CONNECTOR_UNAVAILABLE`, `CHANGED_MEANWHILE` (sự kiện đã bị sửa sau khi hiện thẻ, nên không dời), và `RESULT_UNKNOWN` (có thể đã gửi, không được gửi lại).
2. Giữ nguồn gây lỗi.
3. Cho biết gọi lại sau có ích không.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `notAllowed()` | Tạo lỗi `PERMISSION_DENIED` cho một nguồn chưa được phép đọc |
| `changeNotAllowed()` | Tạo lỗi `PERMISSION_DENIED` khi chưa có quyền gửi email hoặc tạo sự kiện |
| `getCode()` | Mã lỗi |
| `getSource()` | Nguồn; `null` khi lỗi không thuộc nguồn nào |
| `isRetryable()` | Chỉ đúng với `CONNECTOR_UNAVAILABLE` |

### Example (Ví dụ)

`ConnectorException.notAllowed(SourceType.GMAIL)`:

```text
getCode()     → PERMISSION_DENIED
getSource()   → GMAIL
getMessage()  → Gmail may not be read. Sign in with Google again and allow the access
isRetryable() → false
```

## 4. Dependencies (Phụ thuộc)

- Uses: `SourceType`.
- Called by: `GoogleCalls`, `GmailConnector`, `GmailQuery`, `CalendarConnector`, `CalendarRange` ném ra.
- Collaborates with: `ToolResult`, đổi lỗi này thành JSON cho model. Ý nghĩa các mã nằm trong [mcp-tools.md](../../../specs/001-connectors-mcp/contracts/mcp-tools.md).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tham số sai, thiếu quyền, không tìm thấy, hoặc Google không trả lời.
- Nhận dữ liệu từ: nơi phát hiện lỗi.
- Trả dữ liệu cho: bên gọi connector.

## 6. Important Notes

- Business rules: thông báo không chứa token, chữ tìm kiếm hoặc nội dung.
- Design patterns: exception có mã.
- Things to be careful about: cố ý không có `cause`, vì lỗi của Google lặp lại địa chỉ có chữ tìm kiếm. Connector đã tự thử lại rồi, nên đừng thử lại ngay lập tức. `INVALID_TOOL` chưa được dùng.

## 7. My Understanding

Đây là lỗi "an toàn để đưa ra ngoài" của phần đọc dữ liệu. Nó nói loại lỗi và nguồn, nhưng không kể chi tiết riêng tư.
