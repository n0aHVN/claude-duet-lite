# SessionUser

[Về mục lục](../README.md)

[SessionUser.java](../../../backend/src/main/java/com/claudeduet/security/SessionUser.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: là toàn bộ những gì session biết về người dùng.
- Giải quyết: không lưu object đăng nhập của Google (có ID token) trong database session.

## 2. Responsibilities (Trách nhiệm)

1. Giữ `userId` và `email`.
2. Cho Spring Session tên để tìm các session của một người.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getName()` | Trả `userId` dạng chuỗi |
| `userId()`, `email()` | Dữ liệu người dùng |

### Example (Ví dụ)

```text
SessionUser(userId = 00000000-0000-0000-0000-000000000001, email = "minh@example.com")
getName() → "00000000-0000-0000-0000-000000000001"
```

## 4. Dependencies (Phụ thuộc)

- Uses: `AuthenticatedPrincipal`, `Serializable`.
- Called by: `GoogleSignInHandler` tạo ra; `RunController`, `ConnectionController`, `SecurityConfig` đọc.
- Collaborates with: `GoogleConnectionService.disconnect` (tìm session theo tên).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: mọi request đã đăng nhập, qua `@AuthenticationPrincipal`.
- Nhận dữ liệu từ: session trong database.
- Trả dữ liệu cho: controller.

## 6. Important Notes

- Business rules: danh tính luôn đến từ đây, không từ body của request.
- Design patterns: đối tượng giá trị bất biến.
- Things to be careful about: nó được serialize vào database; đổi các trường có thể làm session cũ không đọc được. Nếu đổi `getName()`, ngắt kết nối sẽ không tìm ra session để xóa.

## 7. My Understanding

Đây là "thẻ ra vào" của người dùng trong app. Thẻ chỉ ghi mã số và email, không có chìa khóa nào của Google.
