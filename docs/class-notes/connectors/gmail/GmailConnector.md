# GmailConnector

[Về mục lục](../../README.md)

[GmailConnector.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/GmailConnector.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: tìm và mở email của người dùng, và gửi một email đã được duyệt.
- Giải quyết: che chi tiết của Gmail API, không tải lại email đã đọc, và trả về bằng chứng dạng chung.

## 2. Responsibilities (Trách nhiệm)

1. Tìm email theo `GmailQuery`, mới nhất trước.
2. Mở một email theo mã.
3. Loại email ở Spam và Trash.
4. Đổi email thành `EvidenceRecord`.
5. Lưu email đã đọc vào `KeptEmails`, và dùng lại sau khi hỏi Gmail xem email còn không.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `search()` | Trả tối đa 20 email với đoạn xem trước |
| `get()` | Trả một email với phần chữ của nội dung |
| `sendReply()` | Đọc lại email gốc, kiểm tra người nhận đúng là người gửi, rồi gửi một lần |
| `sendNew()` | Gửi một lần một email mới đã duyệt, không gắn với email nào |
| `findSent()` | Tìm email có dấu của một lần duyệt trong 10 email gửi gần nhất |
| `record()` | Đổi email thành bằng chứng, ghi trường bị thiếu |
| `readable()` | Kiểm tra lại nhãn Spam và Trash |

### Example (Ví dụ)

`search()` với `max_results = 3` gửi 4 request tới Google, nhưng vẫn chỉ là một lần gọi tool:

```text
GET messages?q=after:1797557400 -in:spam -in:trash&maxResults=3   → [18f2a, 18f29, 18f25]
GET messages/18f2a?format=metadata                                → người gửi, tiêu đề, giờ, đoạn xem trước
GET messages/18f29?format=metadata
GET messages/18f25?format=metadata
```

Tìm lại lần nữa thì chỉ còn 2 request, vì cả ba email đã được lưu:

```text
GET messages?q=…&maxResults=3             → [18f2a, 18f29, 18f25]   có email mới thì vẫn thấy
GET messages?q=… is:unread&maxResults=3   → [18f2a]                 trạng thái chưa đọc luôn hỏi lại
```

`get(userId, "18f2a")` gửi 1 request với `format=full` ở lần đầu, các lần sau dùng `format=minimal` để chỉ hỏi email còn không. Nó trả về tối đa 10.000 ký tự đầu của nội dung. `truncated` cho biết email có bị cắt không.

## 4. Dependencies (Phụ thuộc)

- Uses: `GoogleCalls`, `OutgoingMessage`, `KeptEmails`, `MessageText`, `EvidenceRecord`, `ReadResult`, thư viện Gmail.
- Called by: `McpServerConfig`.
- Collaborates with: `GmailQuery`, `ConnectorException`, `GoogleConnectionService.GMAIL_SCOPE`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tra cứu đơn giản hoặc agent cần email.
- Nhận dữ liệu từ: Gmail API.
- Trả dữ liệu cho: bên gọi, dạng `ReadResult`.

## 6. Important Notes

- Business rules: chỉ gửi được thư trả lời (`sendReply()`) và email mới (`sendNew()`) đã duyệt, cả hai qua một chỗ gửi duy nhất; không có hàm sửa hay xóa; `max_results` từ 1 đến 20.
- Design patterns: Adapter.
- Things to be careful about: `search` gửi một request để liệt kê và thêm một request cho mỗi email, tất cả dùng chung giới hạn của `GoogleCalls`. Email bị xóa giữa hai request được bỏ qua. Mở một email đã bị xóa hoặc nằm trong thùng rác thì báo không tìm thấy và xóa luôn bản đã lưu. Email chỉ được lưu sau khi `GoogleCalls` xác nhận kết nối vẫn còn. Đoạn trích của `search` bị cắt còn 500 ký tự, của `get` còn 10.000.

## 7. My Understanding

Class này dịch giữa "tôi muốn tìm email" và Gmail API. Nó đọc và gửi thư đã duyệt, và mọi email đi ra đều đã thành bằng chứng có nguồn.
