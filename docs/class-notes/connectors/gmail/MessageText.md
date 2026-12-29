# MessageText

[Về mục lục](../../README.md)

[MessageText.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/MessageText.java) · `final class` tiện ích

## 1. Purpose (Mục đích)

- Tồn tại để: tìm phần chữ đọc được trong một email.
- Giải quyết: email gồm nhiều phần lồng nhau, nhiều bảng mã và có tệp đính kèm.

## 2. Responsibilities (Trách nhiệm)

1. Đi qua các phần của email để tìm chữ.
2. Ưu tiên chữ thường, sau đó mới tới HTML.
3. Giải mã bảng mã ký tự.
4. Bỏ qua tệp đính kèm.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `of()` | Trả phần chữ, hoặc chuỗi rỗng |
| `find()` | Tìm đệ quy phần có kiểu cần tìm |
| `decode()` | Thử UTF-8 trước, rồi bảng mã được khai báo |
| `charset()` | Đọc bảng mã trong `Content-Type` |

### Example (Ví dụ)

Email có hai phần:

```text
multipart/alternative
├─ text/plain  "Meeting at 10:00"
└─ text/html   "<p>Meeting at <b>10:00</b></p>"
```

`of()` trả về `"Meeting at 10:00"` từ phần `text/plain`. Nếu chỉ có phần HTML thì các thẻ được bỏ đi.

## 4. Dependencies (Phụ thuộc)

- Uses: `HtmlText`, `GmailConnector.header`.
- Called by: `GmailConnector.get()`.
- Collaborates with: thư viện Gmail (`MessagePart`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: mở một email đầy đủ.
- Nhận dữ liệu từ: payload của Gmail.
- Trả dữ liệu cho: `GmailConnector`.

## 6. Important Notes

- Business rules: không bao giờ đọc tệp đính kèm (phần có tên file).
- Design patterns: duyệt cây đệ quy, có giới hạn.
- Things to be careful about: giới hạn 20 tầng, để email cố ý lồng sâu không làm tràn stack. Bảng mã lạ thì dùng UTF-8.

## 7. My Understanding

Email giống một chiếc hộp chứa nhiều hộp con. Class này mở từng hộp, có giới hạn, cho đến khi tìm thấy phần chữ cho người đọc.
