# CalendarRange

[Về mục lục](../../README.md)

[CalendarRange.java](../../../../backend/src/main/java/com/claudeduet/connectors/calendar/CalendarRange.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: mô tả khoảng thời gian cần xem lịch.
- Giải quyết: đảm bảo khoảng thời gian luôn hợp lệ và có giá trị mặc định.

## 2. Responsibilities (Trách nhiệm)

1. Bắt buộc `from` trước `to`.
2. Điền đầu còn thiếu để thành 7 ngày.
3. Từ chối ngày mà Google không đọc được.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `of()` | Tạo khoảng; đầu nào cũng có thể `null` |
| `check()` | Chỉ nhận năm 1970 đến 9998 |

### Example (Ví dụ)

Lúc `2026-12-25T01:30:00Z`:

| `from` | `to` | Kết quả |
|---|---|---|
| `null` | `null` | 25/12 01:30Z đến 01/01 01:30Z |
| `null` | 31/12 00:00Z | 24/12 00:00Z đến 31/12 00:00Z |
| 25/12 01:30Z | 25/12 01:30Z | Lỗi `from must be before to` |

## 4. Dependencies (Phụ thuộc)

- Uses: `ConnectorException`, `SourceType`.
- Called by: `McpServerConfig` tạo nó, `CalendarConnector` đọc nó; `DirectLookup` dùng nó để kiểm tra khoảng thời gian.
- Collaborates with: không có.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước khi liệt kê sự kiện.
- Nhận dữ liệu từ: tham số ngày giờ.
- Trả dữ liệu cho: `CalendarConnector`.

## 6. Important Notes

- Business rules: không có tham số thì xem 7 ngày tới. `GmailQuery` thì ngược lại, xem 7 ngày trước.
- Design patterns: đối tượng giá trị tự kiểm tra; static factory.
- Things to be careful about: sự kiện đã bắt đầu nhưng chưa kết thúc tại `from` vẫn thuộc khoảng. Constructor chỉ kiểm tra thứ tự; giới hạn năm chỉ có trong `of()`.

## 7. My Understanding

Một khoảng thời gian không thể sai thứ tự. Người gọi có thể bỏ trống, và nó tự hiểu là "tuần tới".
