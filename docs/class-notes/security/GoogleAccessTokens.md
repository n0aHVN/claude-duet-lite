# GoogleAccessTokens

[Về mục lục](../README.md)

[GoogleAccessTokens.java](../../../backend/src/main/java/com/claudeduet/security/GoogleAccessTokens.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: cung cấp access token còn hạn, và chỉ giữ nó trong bộ nhớ.
- Giải quyết: không phải xin token mới cho mỗi request, và không lưu token ngắn hạn xuống database.

## 2. Responsibilities (Trách nhiệm)

1. Giữ một token trong bộ nhớ đệm.
2. Xin token mới khi thiếu, sắp hết hạn, hoặc kết nối đã đổi.
3. Đánh dấu cần đăng nhập lại khi Google từ chối.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `forUser()` | Trả token hợp lệ hoặc ném `GoogleAccessException` |
| `activeConnection()` | Bắt buộc kết nối đang `ACTIVE` |
| `refresh()` | Lấy token mới, xử lý trường hợp bị từ chối |

### Example (Ví dụ)

```text
08:00  forUser(minh) → chưa có token  → gọi Google, token hết hạn lúc 09:00
08:30  forUser(minh) → dùng lại token trong bộ nhớ
08:59:30  forUser(minh) → còn dưới 1 phút → gọi Google lấy token mới
Khởi động lại app    → bộ nhớ trống    → gọi Google
```

## 4. Dependencies (Phụ thuộc)

- Uses: `GoogleConnectionService`, `GoogleTokenClient`.
- Called by: `GoogleCalls`.
- Collaborates with: `OAuthCredential` (trạng thái và `updatedAt`), `GoogleAccessException`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước mỗi request tới Gmail hoặc Calendar.
- Nhận dữ liệu từ: kết nối trong database.
- Trả dữ liệu cho: `GoogleCalls`.

## 6. Important Notes

- Business rules: token còn dưới 1 phút thì xin mới; người dùng đã ngắt kết nối thì không nhận được token.
- Design patterns: cache một phần tử.
- Things to be careful about: `forUser` là `synchronized` và có gọi mạng bên trong, nên các lời gọi song song phải chờ nhau. Kết nối được kiểm tra lại sau khi refresh, vì người dùng có thể vừa ngắt. Token gắn với `updatedAt`, nên token của lần đăng nhập cũ không bị dùng lại.

## 7. My Understanding

Class này giống ví giữ một vé ngắn hạn. Vé còn hạn thì dùng tiếp, hết hạn thì đổi vé mới, và mỗi lần dùng đều kiểm tra chủ nhân còn cho phép không.
