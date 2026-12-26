# OAuthCredential

[Về mục lục](../README.md)

[OAuthCredential.java](../../../backend/src/main/java/com/claudeduet/persistence/OAuthCredential.java) · `@Entity`, bảng `oauth_credential`

## 1. Purpose (Mục đích)

- Tồn tại để: lưu kết nối Google.
- Giải quyết: app cần quyền đọc sau khi người dùng đóng trình duyệt, mà không lưu khóa ở dạng đọc được.

## 2. Responsibilities (Trách nhiệm)

1. Giữ refresh token đã mã hóa và các scope được cấp.
2. Giữ trạng thái `ACTIVE` hoặc `REAUTH_REQUIRED`.
3. Giữ thời điểm kết nối và thời điểm thay đổi.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `renew()` | Ghi một lần đăng nhập mới, trạng thái thành `ACTIVE` |
| `requireReauth()` | Đánh dấu cần đăng nhập lại |
| `getGrantedScopes()` | Các quyền, dạng `Set` |
| `getUpdatedAt()` | Phiên bản của kết nối |
| `getConnectedAt()` | Lần kết nối đầu, không đổi khi gia hạn |

### Example (Ví dụ)

| user_id | encrypted_refresh_token | granted_scopes | status |
|---|---|---|---|
| `0000…0001` | các byte đã mã hóa | `email openid https://…/gmail.readonly` | `ACTIVE` |

`requireReauth()` đổi `status` thành `REAUTH_REQUIRED`. Đăng nhập lại gọi `renew()`, và nó trở về `ACTIVE`.

## 4. Dependencies (Phụ thuộc)

- Uses: JPA.
- Called by: `GoogleConnectionService`, `GoogleAccessTokens`, `GoogleCalls`, `ConnectionController`.
- Collaborates with: `TokenCipher` (mã hóa giá trị), `OAuthCredentialRepository`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đăng nhập, xem trạng thái, và mỗi lần đọc Google.
- Nhận dữ liệu từ: `GoogleConnectionService`.
- Trả dữ liệu cho: các class kiểm tra quyền.

## 6. Important Notes

- Business rules: cả database chỉ có tối đa một dòng, do cột `singleton` bảo đảm.
- Design patterns: Entity có hành vi (không có setter tự do).
- Things to be careful about: hai mốc thời gian có vai trò khác nhau. `updatedAt` cho biết token trong bộ nhớ còn đúng không; `connectedAt` cho biết người dùng có ngắt rồi kết nối lại không. Cột `singleton` không có trong class này.

## 7. My Understanding

Đây là bản ghi "app được phép làm gì với Google". Chìa khóa bên trong luôn ở dạng đã mã hóa.
