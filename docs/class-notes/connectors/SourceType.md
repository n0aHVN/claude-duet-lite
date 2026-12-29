# SourceType

[Về mục lục](../README.md)

[SourceType.java](../../../backend/src/main/java/com/claudeduet/connectors/SourceType.java) · `enum`

## 1. Purpose (Mục đích)

- Tồn tại để: cho biết bằng chứng đến từ đâu: `GMAIL` hoặc `CALENDAR`.
- Giải quyết: thống nhất tên nguồn trong mã nguồn và trong thông báo lỗi.

## 2. Responsibilities (Trách nhiệm)

1. Liệt kê các nguồn.
2. Giữ tên hiển thị.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `label()` | Tên trong thông báo: "Gmail", "Google Calendar" |

### Example (Ví dụ)

```text
SourceType.CALENDAR         → CALENDAR           (trong JSON)
SourceType.CALENDAR.label() → "Google Calendar"  (trong câu cho người dùng)
```

## 4. Dependencies (Phụ thuộc)

- Uses: không có.
- Called by: `EvidenceRecord`, `GoogleCalls`, `ConnectorException`, hai connector, `GmailQuery`, `CalendarRange`.
- Collaborates with: không có.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tạo bằng chứng hoặc báo lỗi.
- Nhận dữ liệu từ: hằng số.
- Trả dữ liệu cho: các class connector.

## 6. Important Notes

- Business rules: không có.
- Design patterns: enum có dữ liệu.
- Things to be careful about: tên hằng tạo ra tiền tố của `sourceId`, nên đổi tên sẽ đổi mã nguồn. Khác với `Capability`: `Capability` là thứ yêu cầu cần, còn đây là nơi dữ liệu đến.

## 7. My Understanding

Một nhãn nhỏ nói "cái này từ Gmail" hay "cái này từ lịch".
