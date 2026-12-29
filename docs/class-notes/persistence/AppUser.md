# AppUser

[Về mục lục](../README.md)

[AppUser.java](../../../backend/src/main/java/com/claudeduet/persistence/AppUser.java) · `@Entity`, bảng `app_user`

## 1. Purpose (Mục đích)

- Tồn tại để: đại diện cho người dùng trong app.
- Giải quyết: cho người dùng một mã nội bộ, tách khỏi tài khoản Google.

## 2. Responsibilities (Trách nhiệm)

1. Giữ mã nội bộ, mã ổn định của Google (`googleSubject`) và email.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getId()` | Mã nội bộ, dùng ở mọi bảng khác |
| `getGoogleSubject()` | Mã của Google, không đổi |
| `setEmail()` | Cập nhật email khi đăng nhập lại |

### Example (Ví dụ)

| id | google_subject | email | created_at |
|---|---|---|---|
| `0000…0001` | `1234567890` | `minh@example.com` | 2026-12-23 09:00 |

Minh đổi địa chỉ email thì `email` thay đổi, còn `google_subject` vẫn như cũ.

## 4. Dependencies (Phụ thuộc)

- Uses: JPA.
- Called by: `GoogleConnectionService`, `GoogleSignInHandler`.
- Collaborates with: `AppUserRepository`, `OAuthCredential` (cùng mã người dùng).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đăng nhập.
- Nhận dữ liệu từ: thông tin Google trả về.
- Trả dữ liệu cho: `SessionUser` được tạo từ nó.

## 6. Important Notes

- Business rules: email chỉ để hiển thị; nhận dạng bằng `googleSubject`, vì email có thể đổi.
- Design patterns: Entity.
- Things to be careful about: constructor rỗng `protected` là dành cho JPA. Đừng tìm người dùng theo email.

## 7. My Understanding

Đây là hồ sơ của người dùng trong app. Điều cần nhớ là nhận ra người bằng mã của Google, không phải bằng email.
