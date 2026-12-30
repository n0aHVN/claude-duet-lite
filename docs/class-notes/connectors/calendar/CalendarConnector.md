# CalendarConnector

[Về mục lục](../../README.md)

[CalendarConnector.java](../../../../backend/src/main/java/com/claudeduet/connectors/calendar/CalendarConnector.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: liệt kê sự kiện trong lịch chính của người dùng, và tạo hoặc dời một sự kiện đã được duyệt.
- Giải quyết: che chi tiết của Calendar API và trả về bằng chứng dạng chung.

## 2. Responsibilities (Trách nhiệm)

1. Lấy sự kiện trong một `CalendarRange`, sớm nhất trước.
2. Đọc nhiều trang khi cần, tối đa 5 trang.
3. Bỏ sự kiện đã hủy.
4. Tạo một sự kiện với mã do app chọn, không có khách mời, không thử lại; tìm sự kiện theo mã đó.
5. Đổi sự kiện thành `EvidenceRecord`, gồm giờ, múi giờ, địa điểm và người tham dự.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `list()` | Trả tối đa 20 sự kiện |
| `create()` | Tạo một `NewEvent`; chỉ gọi Google một lần |
| `move()` | Chỉ đổi giờ bắt đầu và kết thúc, và chỉ khi sự kiện chưa bị sửa (`If-Match`); không báo cho ai |
| `search()` | Tìm sự kiện theo từ khóa |
| `find()` | Đọc một sự kiện theo mã, trả về `FoundEvent`; không có thì trống |
| `record()` | Đổi sự kiện thành bằng chứng |
| `addAttendees()` | Thêm người tham dự (không tính phòng họp), tối đa 20 tên |
| `time()` | Ngày cho sự kiện cả ngày, hoặc giờ kèm độ lệch múi giờ |

### Example (Ví dụ)

Metadata của một sự kiện:

```json
{
  "title": "Alpha review",
  "start": "2026-12-28T10:30:00+07:00",
  "end": "2026-12-28T11:30:00+07:00",
  "time_zone": "Asia/Ho_Chi_Minh",
  "all_day": false,
  "location": "Room 5",
  "updated": "2026-12-27T02:00:00Z",
  "attendees": ["Lan Tran <lan@example.com>"],
  "attendee_count": 1
}
```

Sự kiện không có địa điểm thì không có `location`. Sự kiện không có mô tả thì `"missing_fields": ["excerpt"]`.

## 4. Dependencies (Phụ thuộc)

- Uses: `NewEvent`, `FoundEvent`, `GoogleCalls`, `HtmlText`, `EvidenceRecord`, `ReadResult`, thư viện Calendar.
- Called by: `McpServerConfig`.
- Collaborates with: `CalendarRange`, `ConnectorException`, `GoogleConnectionService.CALENDAR_SCOPE`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: sau này, khi một pattern cần lịch.
- Nhận dữ liệu từ: Google Calendar API.
- Trả dữ liệu cho: bên gọi, dạng `ReadResult`.

## 6. Important Notes

- Business rules: mỗi lần lặp của sự kiện định kỳ là một sự kiện riêng; chỉ tạo sự kiện, hoặc đổi giờ một sự kiện; không bao giờ xóa.
- Design patterns: Adapter.
- Things to be careful about: còn trang tiếp mà chưa có sự kiện nào thì báo lỗi, không nói "không có gì". Google tự điền giờ kết thúc cho sự kiện không có giờ kết thúc, nên phải xem `endTimeUnspecified`. Với sự kiện cả ngày, ngày kết thúc không thuộc sự kiện. `updated` là lần thay đổi cuối của bất kỳ điều gì, kể cả câu trả lời của khách mời, nên không có nghĩa là cuộc họp đã bị dời.

## 7. My Understanding

Class này đọc lịch và cẩn thận với các chi tiết dễ sai về thời gian. Khi không chắc chắn, nó báo thiếu hoặc báo lỗi thay vì đoán.
