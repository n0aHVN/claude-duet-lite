# TokenCipher

[Về mục lục](../README.md)

[TokenCipher.java](../../../backend/src/main/java/com/claudeduet/security/TokenCipher.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: mã hóa refresh token trước khi lưu.
- Giải quyết: ai đọc được database cũng không dùng được khóa Google.

## 2. Responsibilities (Trách nhiệm)

1. Kiểm tra khóa mã hóa khi khởi động.
2. Mã hóa và giải mã bằng AES-256-GCM.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `encrypt()` | Chuỗi → byte đã mã hóa |
| `decrypt()` | Byte → chuỗi; lỗi nếu khóa đổi hoặc dữ liệu bị sửa |
| `decodeKey()` | Đọc khóa Base64, bắt buộc đúng 32 byte |

### Example (Ví dụ)

```text
encrypt("<refresh token>") → các byte khác nhau ở mỗi lần gọi
decrypt(các byte đó)       → "<refresh token>"
decrypt(byte bị sửa)       → lỗi
```

Khóa sai làm app không khởi động được: `TOKEN_ENCRYPTION_KEY must be 32 random bytes in Base64. See docs/09-runbook.md.`

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Security Crypto, cài đặt `app.token-encryption-key`.
- Called by: `GoogleConnectionService`.
- Collaborates with: `OAuthCredential` (nơi lưu kết quả).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: lưu kết nối (mã hóa) và khi cần refresh token (giải mã).
- Nhận dữ liệu từ: `GoogleConnectionService`.
- Trả dữ liệu cho: `GoogleConnectionService`.

## 6. Important Notes

- Business rules: thiếu khóa hoặc khóa sai thì app không khởi động.
- Design patterns: bọc thư viện mã hóa sau một API nhỏ.
- Things to be careful about: đổi khóa thì token cũ không giải mã được, và người dùng phải kết nối lại. Lỗi gốc bị bỏ đi vì có thể chứa một phần khóa. GCM còn phát hiện dữ liệu bị sửa.

## 7. My Understanding

Đây là két sắt cho refresh token. Khóa két nằm ngoài database, nên mất database chưa phải là mất token.
