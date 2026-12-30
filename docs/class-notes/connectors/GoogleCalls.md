# GoogleCalls

[Về mục lục](../README.md)

[GoogleCalls.java](../../../backend/src/main/java/com/claudeduet/connectors/GoogleCalls.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: là đường duy nhất để đọc dữ liệu từ Google.
- Giải quyết: kiểm tra quyền, giới hạn thời gian, thử lại và phân loại lỗi chỉ cần viết một lần.

## 2. Responsibilities (Trách nhiệm)

1. Kiểm tra kết nối và scope trước khi đọc, và kiểm tra lại sau khi đọc.
2. Gắn access token và timeout vào mỗi request.
3. Thử lại lỗi tạm thời, tối đa 2 lần cho cả lần đọc.
4. Đổi mọi lỗi thành `ConnectorException`.
5. Gửi một thay đổi đúng một lần, không bao giờ thử lại.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `read()` | Chạy một lần đọc, gồm một hoặc nhiều request |
| `Session.send()` | Gửi một request chỉ đọc, thử lại khi được |
| `change()` | Như `read()`, nhưng cho một thay đổi; kết quả vẫn được tính nếu người dùng vừa ngắt kết nối |
| `Session.sendOnce()` | Gửi một lần; câu trả lời không rõ, hoặc 409 (mã đã có sẵn), thành `RESULT_UNKNOWN`; 412 (sự kiện đã bị sửa) thành `CHANGED_MEANWHILE` |
| `Session.pause()` | Chờ trước khi thử lại, có kiểm tra giới hạn |
| `temporary()` | Lỗi này có nên thử lại không |

### Example (Ví dụ)

Google đang bận trong lúc đọc:

```text
Lần 1: 429, Retry-After: 2 → đợi 2 giây
Lần 2: 503                 → đợi 1.0 đến 1.5 giây
Lần 3: 200                 → trả kết quả
```

Nếu lần 3 vẫn lỗi tạm thời: `CONNECTOR_UNAVAILABLE`, "Gmail did not answer. Try again later". Mã 404 thì không thử lại, và thành `NOT_FOUND` ngay.

## 4. Dependencies (Phụ thuộc)

- Uses: `Backoff` (tính thời gian chờ, đọc `Retry-After`), `GoogleAccessTokens`, `GoogleConnectionService`, thư viện Google API, cài đặt `app.google.read-limit` và `app.google.retry-delay`.
- Called by: `GmailConnector`, `CalendarConnector`.
- Collaborates with: `ConnectorException`, `SourceType`, `OAuthCredential`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: một connector cần dữ liệu từ Google.
- Nhận dữ liệu từ: connector: user, nguồn, scope, và hàm đọc.
- Trả dữ liệu cho: connector.

## 6. Important Notes

- Business rules: thiếu quyền thì `PERMISSION_DENIED`; người dùng ngắt kết nối giữa chừng thì bỏ kết quả.
- Design patterns: Execute-around (hàm đọc được truyền vào `read`); retry với exponential backoff và jitter.
- Things to be careful about: Google có thể trả về câu trả lời không có nội dung khi không tìm thấy gì; `send` đổi nó thành một đối tượng rỗng, không bao giờ trả `null`. Giới hạn 30 giây và 2 lần thử lại là chung cho cả lần đọc, không phải cho từng request. `send` chỉ dùng cho request chỉ đọc, vì có thể gửi lại. Mã 403 có hai nghĩa: thiếu quyền (không thử lại) hoặc quá nhanh (thử lại).

## 7. My Understanding

Mọi lần đọc Google đều đi qua cánh cửa này. Các connector chỉ lo "hỏi gì", còn class này lo "có được phép không, chờ bao lâu, lỗi thì làm sao".
