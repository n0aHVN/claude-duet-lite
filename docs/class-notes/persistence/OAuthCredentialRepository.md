# OAuthCredentialRepository

[Về mục lục](../README.md)

[OAuthCredentialRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/OAuthCredentialRepository.java) · Spring Data `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: đọc, ghi và xóa kết nối Google.
- Giải quyết: truy cập database mà không viết SQL.

## 2. Responsibilities (Trách nhiệm)

1. Các thao tác có sẵn của `JpaRepository`; không có hàm riêng.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `findById()`, `findAll()`, `save()`, `deleteById()` | Có sẵn từ `JpaRepository` |

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Data JPA, `OAuthCredential`.
- Called by: `GoogleConnectionService`.
- Collaborates with: bảng `oauth_credential`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: kết nối, kiểm tra và ngắt kết nối.
- Nhận dữ liệu từ: database.
- Trả dữ liệu cho: `GoogleConnectionService`.

## 6. Important Notes

- Business rules: khóa chính là mã người dùng.
- Design patterns: Repository.
- Things to be careful about: đừng dùng trực tiếp ở nơi khác; mọi luật nằm trong `GoogleConnectionService`.

## 7. My Understanding

Cửa vào bảng chỉ có một dòng. Chỉ `GoogleConnectionService` nên mở cửa này.
