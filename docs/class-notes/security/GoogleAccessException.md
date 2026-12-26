# GoogleAccessException

[Về mục lục](../README.md)

[GoogleAccessException.java](../../../backend/src/main/java/com/claudeduet/security/GoogleAccessException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo rằng không lấy được access token.
- Giải quyết: bên gọi biết nên thử lại hay nên yêu cầu đăng nhập lại.

## 2. Responsibilities (Trách nhiệm)

1. Giữ lý do `REAUTH_REQUIRED` hoặc `UNAVAILABLE`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getReason()` | Trả lý do |

### Example (Ví dụ)

| Lý do | Khi nào | Việc cần làm |
|---|---|---|
| `REAUTH_REQUIRED` | Người dùng đã hủy quyền ở trang của Google | Đăng nhập lại |
| `UNAVAILABLE` | Google trả 503 | Thử lại sau |

## 4. Dependencies (Phụ thuộc)

- Uses: `RuntimeException`.
- Called by: `GoogleTokenClient`, `GoogleAccessTokens` ném ra.
- Collaborates with: `GoogleCalls` (đổi thành `ConnectorException` hoặc thử lại).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: xin token thất bại hoặc kết nối không còn hoạt động.
- Nhận dữ liệu từ: response của Google hoặc trạng thái kết nối.
- Trả dữ liệu cho: `GoogleCalls`.

## 6. Important Notes

- Business rules: `REAUTH_REQUIRED` không thử lại; `UNAVAILABLE` có thể thử lại.
- Design patterns: exception có mã lý do.
- Things to be careful about: thông báo không bao giờ được chứa token.

## 7. My Understanding

Lỗi này trả lời một câu hỏi duy nhất: chờ rồi thử lại có ích không, hay người dùng phải tự làm gì đó.
