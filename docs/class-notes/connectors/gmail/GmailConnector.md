# GmailConnector

[Về mục lục](../../README.md)

[GmailConnector.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/GmailConnector.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: tìm và mở email của người dùng, chỉ đọc.
- Giải quyết: che chi tiết của Gmail API và trả về bằng chứng dạng chung.

## 2. Responsibilities (Trách nhiệm)

1. Tìm email theo `GmailQuery`, mới nhất trước.
2. Mở một email theo mã.
3. Loại email ở Spam và Trash.
4. Đổi email thành `EvidenceRecord`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `search()` | Trả tối đa 20 email với đoạn xem trước |
| `get()` | Trả một email với phần chữ của nội dung |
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

`get(userId, "18f2a")` chỉ gửi 1 request với `format=full`, và trả về tối đa 10.000 ký tự đầu của nội dung. `truncated` cho biết email có bị cắt không.

## 4. Dependencies (Phụ thuộc)

- Uses: `GoogleCalls`, `MessageText`, `EvidenceRecord`, `ReadResult`, thư viện Gmail.
- Called by: `McpServerConfig`.
- Collaborates with: `GmailQuery`, `ConnectorException`, `GoogleConnectionService.GMAIL_SCOPE`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tra cứu đơn giản hoặc agent cần email.
- Nhận dữ liệu từ: Gmail API.
- Trả dữ liệu cho: bên gọi, dạng `ReadResult`.

## 6. Important Notes

- Business rules: không có hàm gửi, sửa hay xóa; `max_results` từ 1 đến 20.
- Design patterns: Adapter.
- Things to be careful about: `search` gửi một request để liệt kê và thêm một request cho mỗi email, tất cả dùng chung giới hạn của `GoogleCalls`. Email bị xóa giữa hai request được bỏ qua. Đoạn trích của `search` bị cắt còn 500 ký tự, của `get` còn 10.000.

## 7. My Understanding

Class này dịch giữa "tôi muốn tìm email" và Gmail API. Nó chỉ biết đọc, và mọi email đi ra đều đã thành bằng chứng có nguồn.
