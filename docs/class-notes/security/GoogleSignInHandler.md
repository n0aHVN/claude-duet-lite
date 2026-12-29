# GoogleSignInHandler

[Về mục lục](../README.md)

[GoogleSignInHandler.java](../../../backend/src/main/java/com/claudeduet/security/GoogleSignInHandler.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: hoàn tất đăng nhập Google và đưa trình duyệt về frontend.
- Giải quyết: sau khi Google xác nhận, app còn phải lưu kết nối, tạo session riêng và xử lý thất bại.

## 2. Responsibilities (Trách nhiệm)

1. Lưu kết nối qua `GoogleConnectionService`.
2. Thay object đăng nhập của Google trong session bằng `SessionUser`.
3. Khi thất bại: hủy session và chuyển về trang chủ kèm mã lỗi.
4. Hủy quyền vừa cấp nếu là tài khoản Google khác.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `onAuthenticationSuccess()` | Lưu kết nối, đổi session, chuyển hướng |
| `onAuthenticationFailure()` | Chuyển hướng với `access_denied` hoặc `sign_in_failed` |
| `replaceGoogleLogin()` | Ghi đè object của Google (có ID token) bằng `SessionUser` |
| `reject()` | Xóa ngữ cảnh, hủy session, báo lỗi |

### Example (Ví dụ)

| Chuyện xảy ra ở Google | Trình duyệt được đưa về |
|---|---|
| Đăng nhập thành công | `http://localhost:3000/` |
| Người dùng bấm hủy | `http://localhost:3000/?error=access_denied` |
| Đã có tài khoản khác đang kết nối | `http://localhost:3000/?error=account_mismatch` |
| Lỗi khác | `http://localhost:3000/?error=sign_in_failed` |

## 4. Dependencies (Phụ thuộc)

- Uses: `GoogleConnectionService`, `RequestAuthorizedClients`, `SessionUser`, cài đặt `app.frontend-url`.
- Called by: Spring Security, do `SecurityConfig` đăng ký.
- Collaborates with: `AccountMismatchException`, `AppUser`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: Google chuyển trình duyệt về backend, bước cuối của đăng nhập.
- Nhận dữ liệu từ: Spring Security và token đặt trong request.
- Trả dữ liệu cho: trình duyệt (chuyển hướng) và session.

## 6. Important Notes

- Business rules: chỉ một tài khoản Google được kết nối tại một thời điểm.
- Design patterns: Strategy/callback của Spring Security (success và failure handler).
- Things to be careful about: việc thay session phải xảy ra trong cùng request, trước khi session được ghi vào database. Mã lỗi có thể đến từ URL, nên được làm sạch trước khi log.

## 7. My Understanding

Class này là "bàn tiếp nhận" sau khi Google xác nhận. Nó lưu chìa khóa, phát cho trình duyệt một thẻ nhỏ của riêng app, và không để token của Google lọt vào session.
