# GoogleTokenClient

[Về mục lục](../README.md)

[GoogleTokenClient.java](../../../backend/src/main/java/com/claudeduet/security/GoogleTokenClient.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: gọi hai địa chỉ của Google: đổi refresh token lấy access token, và hủy token.
- Giải quyết: tách chi tiết HTTP khỏi luật kết nối.

## 2. Responsibilities (Trách nhiệm)

1. Lấy access token mới.
2. Hủy một token.
3. Phân biệt "phải đăng nhập lại" với "Google tạm thời lỗi".

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `refresh()` | Trả `AccessToken` kèm thời điểm hết hạn |
| `revoke()` | Đúng khi token chắc chắn không còn dùng được |
| `errorCode()` | Đọc mã lỗi trong response của Google |

### Example (Ví dụ)

```text
POST https://oauth2.googleapis.com/token
grant_type=refresh_token&refresh_token=<refresh token>&client_id=…&client_secret=…

200 { "access_token": "<access token>", "expires_in": 3599 }  → AccessToken, hết hạn sau khoảng 1 giờ
400 { "error": "invalid_grant" }                               → GoogleAccessException REAUTH_REQUIRED
503                                                            → GoogleAccessException UNAVAILABLE
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RestClient`, `ClientRegistrationRepository`, cài đặt `app.google.revoke-uri`.
- Called by: `GoogleAccessTokens` (`refresh`), `GoogleConnectionService` (`revoke`).
- Collaborates with: `GoogleAccessException`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: access token thiếu hoặc sắp hết hạn; khi ngắt kết nối; khi từ chối tài khoản khác.
- Nhận dữ liệu từ: refresh token đã giải mã.
- Trả dữ liệu cho: class gọi nó.

## 6. Important Notes

- Business rules: `invalid_grant` nghĩa là người dùng phải đăng nhập lại.
- Design patterns: Adapter/Gateway cho API bên ngoài.
- Things to be careful about: chỉ thử một lần, bên gọi quyết định thử lại. Timeout là 5 giây kết nối và 10 giây đọc. `revoke` coi `invalid_token` là thành công vì token đã chết sẵn.

## 7. My Understanding

Đây là người đưa thư giữa app và Google cho riêng chuyện token. Nó không giữ gì, chỉ hỏi và dịch câu trả lời của Google thành ý nghĩa rõ ràng.
