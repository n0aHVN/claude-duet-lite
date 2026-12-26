# AccountMismatchException

[Về mục lục](../README.md)

[AccountMismatchException.java](../../../backend/src/main/java/com/claudeduet/security/AccountMismatchException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo rằng đã có một tài khoản Google khác đang kết nối.
- Giải quyết: không để tài khoản thứ hai ghi đè hoặc trộn dữ liệu với tài khoản đầu.

## 2. Responsibilities (Trách nhiệm)

1. Mang một thông báo cố định, không nêu tài khoản nào.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| Constructor | Đặt thông báo |

### Example (Ví dụ)

Minh đang kết nối, rồi Lan đăng nhập trên cùng app:

```text
connect("<Google ID của Lan>", "lan@example.com", …) → AccountMismatchException
→ trình duyệt về http://localhost:3000/?error=account_mismatch
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RuntimeException`.
- Called by: `GoogleConnectionService.connect()` ném ra.
- Collaborates with: `GoogleSignInHandler` (hủy quyền vừa cấp, báo `account_mismatch`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đăng nhập bằng tài khoản khác lúc đang có kết nối.
- Nhận dữ liệu từ: so sánh Google subject với kết nối hiện có.
- Trả dữ liệu cho: `GoogleSignInHandler`.

## 6. Important Notes

- Business rules: muốn đổi tài khoản thì phải ngắt kết nối tài khoản cũ trước.
- Design patterns: exception theo nghiệp vụ.
- Things to be careful about: khi bắt lỗi này phải hủy quyền Google vừa cấp, nếu không quyền thừa sẽ còn ở Google.

## 7. My Understanding

App chỉ phục vụ một tài khoản Google tại một thời điểm. Lỗi này là cách nói "chỗ đã có người", và handler trả lại chìa khóa của người đến sau.
