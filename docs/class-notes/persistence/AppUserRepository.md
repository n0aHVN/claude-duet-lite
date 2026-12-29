# AppUserRepository

[Về mục lục](../README.md)

[AppUserRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/AppUserRepository.java) · Spring Data `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: đọc và ghi `AppUser`.
- Giải quyết: không phải viết SQL cho các thao tác cơ bản.

## 2. Responsibilities (Trách nhiệm)

1. Các thao tác có sẵn của `JpaRepository`.
2. Tìm người dùng theo mã Google.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `findByGoogleSubject()` | Tìm theo mã ổn định của Google |

### Example (Ví dụ)

```text
findByGoogleSubject("1234567890") → AppUser của Minh
findByGoogleSubject("999")        → Optional.empty
```

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Data JPA, `AppUser`.
- Called by: `GoogleConnectionService`.
- Collaborates with: bảng `app_user`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: lưu một lần đăng nhập.
- Nhận dữ liệu từ: database.
- Trả dữ liệu cho: `GoogleConnectionService`.

## 6. Important Notes

- Business rules: không có.
- Design patterns: Repository.
- Things to be careful about: Spring tạo câu truy vấn từ tên hàm, nên đổi tên trường trong entity thì phải đổi tên hàm.

## 7. My Understanding

Đây là cửa vào bảng người dùng. Câu hỏi riêng duy nhất của nó là "đã biết tài khoản Google này chưa?".
