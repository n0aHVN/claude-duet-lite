# ConnectionController

[Về mục lục](../README.md)

[ConnectionController.java](../../../backend/src/main/java/com/claudeduet/api/ConnectionController.java) · `@RestController`

## 1. Purpose (Mục đích)

- Tồn tại để: cho frontend biết và thay đổi trạng thái kết nối Google và session.
- Giải quyết: frontend cần biết đã đăng nhập chưa, có quyền đọc Gmail và Calendar không, và cần CSRF token để gửi lệnh thay đổi.

## 2. Responsibilities (Trách nhiệm)

1. Trả trạng thái kết nối, quyền và CSRF token.
2. Đăng xuất khỏi app (chỉ kết thúc session).
3. Ngắt kết nối Google (xóa khóa đã lưu rồi kết thúc session).

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `connection()` | `GET /api/connection`: trạng thái, email, quyền, CSRF |
| `signOut()` | `POST /api/session/sign-out`: hủy session, trả 204 |
| `disconnect()` | `DELETE /api/connection`: ngắt Google, cho biết Google đã xác nhận chưa |
| `access()` | Đổi một scope (đọc Gmail, gửi email, đọc lịch, tạo sự kiện) thành `GRANTED` hoặc `MISSING` |

### Example (Ví dụ)

`GET /api/connection` khi đã đăng nhập:

```json
{
  "signedIn": true,
  "email": "minh@example.com",
  "status": "ACTIVE",
  "gmail": "GRANTED",
  "sending": "GRANTED",
  "calendar": "MISSING",
  "creating": "MISSING",
  "csrf": { "header": "X-CSRF-TOKEN", "token": "…" }
}
```

Khi chưa đăng nhập: `{ "signedIn": false }`. Ở ví dụ trên, người dùng đã không cho phép đọc lịch.

## 4. Dependencies (Phụ thuộc)

- Uses: `GoogleConnectionService`, `SessionUser`, `OAuthCredential`.
- Called by: frontend, qua `frontend/lib/api.ts`.
- Collaborates with: `SecurityConfig` (quyết định ai được gọi).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: mở trang, bấm đăng xuất hoặc ngắt kết nối; và trước mỗi lệnh thay đổi để lấy CSRF token.
- Nhận dữ liệu từ: session (`SessionUser`) và database qua service.
- Trả dữ liệu cho: Next.js server, dạng JSON.

## 6. Important Notes

- Business rules: đăng xuất khác ngắt kết nối. Đăng xuất giữ refresh token đã lưu, ngắt kết nối thì xóa.
- Design patterns: controller mỏng; dùng `record` làm DTO.
- Things to be careful about: chỉ `GET /api/connection` cho phép chưa đăng nhập, nên `user` có thể là `null` ở đó. Không trả token Google hoặc ngày tháng nội bộ ra ngoài.

## 7. My Understanding

Class này là "bảng trạng thái" của kết nối Google. Nó hỏi service rồi đổi kết quả thành JSON, không tự quyết định luật nào.
