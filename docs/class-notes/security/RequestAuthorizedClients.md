# RequestAuthorizedClients

[Về mục lục](../README.md)

[RequestAuthorizedClients.java](../../../backend/src/main/java/com/claudeduet/security/RequestAuthorizedClients.java) · cài đặt `OAuth2AuthorizedClientRepository`

## 1. Purpose (Mục đích)

- Tồn tại để: chuyển token của Google tới handler trong phạm vi một request.
- Giải quyết: các cài đặt có sẵn của Spring giữ token ở dạng chữ thường không mã hóa.

## 2. Responsibilities (Trách nhiệm)

1. Đặt `OAuth2AuthorizedClient` vào thuộc tính của request.
2. Đọc lại hoặc xóa nó trong cùng request.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `saveAuthorizedClient()` | Đặt vào request |
| `loadAuthorizedClient()` | Đọc từ request |
| `removeAuthorizedClient()` | Xóa khỏi request |
| `get()` | Lối đọc ngắn cho `GoogleSignInHandler` |

### Example (Ví dụ)

```text
Trong một request đăng nhập:
Spring              → saveAuthorizedClient(token của Google)
GoogleSignInHandler → get(request) → lấy token, mã hóa rồi lưu
Hết request         → token trong bộ nhớ của request biến mất
```

## 4. Dependencies (Phụ thuộc)

- Uses: Servlet API, Spring Security OAuth2.
- Called by: Spring Security, `GoogleSignInHandler`.
- Collaborates with: `SecurityConfig` (tạo nó).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: Spring vừa đổi mã đăng nhập lấy token.
- Nhận dữ liệu từ: Spring Security.
- Trả dữ liệu cho: `GoogleSignInHandler`.

## 6. Important Notes

- Business rules: token không được nằm trong session, bộ nhớ dài hạn hoặc database ở dạng chưa mã hóa.
- Design patterns: Repository (bản chỉ sống trong một request).
- Things to be careful about: sau khi request kết thúc, dữ liệu mất. Đó là chủ ý; muốn dùng token về sau phải qua `GoogleAccessTokens`.

## 7. My Understanding

Nó là chiếc khay chuyển tay token từ Spring sang handler. Hết request thì khay trống, nên không có bản token nào bị bỏ quên.
