# GoogleConnectionService

[Về mục lục](../README.md)

[GoogleConnectionService.java](../../../backend/src/main/java/com/claudeduet/security/GoogleConnectionService.java) · `@Service`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa mọi luật về kết nối Google duy nhất.
- Giải quyết: kết nối, gia hạn, cần đăng nhập lại và ngắt kết nối phải nhất quán.

## 2. Responsibilities (Trách nhiệm)

1. Lưu một lần đăng nhập, với refresh token đã mã hóa.
2. Giữ luật chỉ một tài khoản.
3. Quyết định có cần hỏi lại sự đồng ý không.
4. Ngắt kết nối: xóa khóa, xóa mọi email đã lưu cùng danh sách của phần theo dõi email, hủy thẻ đang chờ và xóa nội dung thư đã viết, kết thúc mọi session, rồi báo Google.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `connect()` | Lưu hoặc gia hạn kết nối |
| `current()` | Kết nối duy nhất của app, cho các việc chạy không có người dùng hỏi |
| `find()` | Lấy kết nối của một người dùng |
| `findUsable()` | Như `find()`, nhưng chỉ khi kết nối còn dùng được và Google đã cấp quyền cần thiết |
| `needsConsent()` | Đúng khi khóa đã lưu không dùng được hoặc thiếu quyền |
| `refreshToken()` | Giải mã khóa; rỗng nếu không giải mã được |
| `requireReauth()` | Đánh dấu cần đăng nhập lại |
| `disconnect()` | Xóa tại chỗ trước, rồi hủy ở Google |
| `revokeUnused()` | Hủy quyền của tài khoản bị từ chối |

### Example (Ví dụ)

Kết quả của `connect()`:

| Đang lưu | Người đăng nhập | Kết quả |
|---|---|---|
| Chưa có gì | `minh@example.com` | Tạo `AppUser` và `OAuthCredential` |
| Kết nối của Minh | Minh, Google không gửi refresh token | Giữ khóa cũ, cập nhật scope |
| Kết nối của Minh | `lan@example.com` | `AccountMismatchException` |

`findUsable(userId, GMAIL_SCOPE)` rỗng nếu Minh đã không cho phép đọc Gmail.

## 4. Dependencies (Phụ thuộc)

- Uses: `AppUserRepository`, `OAuthCredentialRepository`, `KeptEmailRepository`, `EmailWatchStateRepository`, `FoundEmailRepository`, `ApprovalService`, `TokenCipher`, `GoogleTokenClient`, kho session của Spring.
- Called by: `ConnectionController`, `GoogleSignInHandler`, `SecurityConfig`, `GoogleAccessTokens`, `GoogleCalls`, `ToolExecutor`, `SignalListener`, `UpdateTimer`.
- Collaborates with: `AccountMismatchException`; các connector dùng hằng `GMAIL_SCOPE`, `CALENDAR_SCOPE` và `CALENDAR_WRITE_SCOPE`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đăng nhập, xem trạng thái, trước và sau mỗi lần đọc Google, ngắt kết nối.
- Nhận dữ liệu từ: handler, controller và database.
- Trả dữ liệu cho: các class gọi nó.

## 6. Important Notes

- Business rules: một kết nối duy nhất; quyền chỉ đọc cho Gmail và lịch, thêm quyền `gmail.send` để gửi thư đã duyệt và `calendar.events` để tạo sự kiện đã duyệt; không có refresh token mới thì giữ cái cũ, nếu cái cũ còn dùng được.
- Design patterns: domain service.
- Things to be careful about: `disconnect` xóa `email_watch` trước `email_triage`, để một lần kiểm tra đang chạy không ghi thêm gì. `disconnect` xóa dữ liệu ở máy trước, nên vẫn thành công khi không gọi được Google; giá trị trả về chỉ nói Google có xác nhận không. `requireReauth` không làm gì nếu người dùng đã đăng nhập lại sau thời điểm `asOf`.

## 7. My Understanding

Class này là người giữ "hồ sơ kết nối Google". Mọi thay đổi đều đi qua đây, nên các luật một tài khoản, mã hóa và xóa sạch chỉ cần viết một lần.
