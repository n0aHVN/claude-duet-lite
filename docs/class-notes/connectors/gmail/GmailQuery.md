# GmailQuery

[Về mục lục](../../README.md)

[GmailQuery.java](../../../../backend/src/main/java/com/claudeduet/connectors/gmail/GmailQuery.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: mô tả điều kiện tìm email và tạo chuỗi tìm kiếm an toàn.
- Giải quyết: Gmail có ngôn ngữ tìm kiếm riêng, nên chữ nhập vào có thể vô tình hoặc cố ý thành toán tử.

## 2. Responsibilities (Trách nhiệm)

1. Kiểm tra độ dài và khoảng thời gian.
2. Đặt khoảng mặc định là 7 ngày.
3. Đặt từng từ trong ngoặc kép và loại Spam, Trash, thư nháp.
4. Chọn thư nhận được, thư đã gửi, hay cả hai (`Mailbox`); mặc định là thư nhận được.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `of()` | Tạo query, tham số nào cũng có thể `null` |
| `text()` | Chuỗi tìm kiếm gửi cho Gmail |
| `words()` | Tách từ và bỏ mọi loại dấu ngoặc kép |
| `toString()` | Không hiện chữ tìm kiếm |

### Example (Ví dụ)

Lúc `2026-12-25T01:30:00Z`:

| Tham số | `text()` |
|---|---|
| keywords `Alpha budget`, sender `lan@example.com`, chỉ thư chưa đọc | `"Alpha" "budget" from:"lan@example.com" after:1797557400 is:unread -in:sent -in:drafts -in:spam -in:trash` |
| keywords `from:boss "x"` | `"from:boss" "x" after:1797557400 -in:sent -in:drafts -in:spam -in:trash` |
| mailbox `SENT` | `after:1797557400 in:sent -in:spam -in:trash` |

Dòng thứ hai cho thấy `from:boss` chỉ còn là chữ thường, không phải lệnh tìm kiếm của Gmail. `1797557400` là 7 ngày trước đó.

## 4. Dependencies (Phụ thuộc)

- Uses: `ConnectorException`, `SourceType`.
- Called by: `McpServerConfig` tạo nó, `GmailConnector.search()` dùng `text()`; `DirectLookup` dùng nó để kiểm tra giá trị tìm kiếm.
- Collaborates with: Gmail search.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước khi tìm email.
- Nhận dữ liệu từ: tham số tìm kiếm; sau này do model đề xuất.
- Trả dữ liệu cho: `GmailConnector`.

## 6. Important Notes

- Business rules: từ khóa tối đa 200 ký tự, người gửi tối đa 254. Email tự gửi cho mình tính là thư đã gửi.
- Design patterns: đối tượng giá trị tự kiểm tra; static factory.
- Things to be careful about: phải bỏ cả ngoặc kép cong (“ ”), nếu không từ đó có thể thoát khỏi ngoặc. Thời gian gửi dạng giây, vì Gmail hiểu ngày thường theo múi giờ của nó.

## 7. My Understanding

Nó giống việc chống SQL injection, nhưng cho ô tìm kiếm của Gmail. Mọi chữ nhập vào chỉ là chữ, không thể biến thành lệnh tìm kiếm.
