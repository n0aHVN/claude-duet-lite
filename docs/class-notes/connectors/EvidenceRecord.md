# EvidenceRecord

[Về mục lục](../README.md)

[EvidenceRecord.java](../../../backend/src/main/java/com/claudeduet/connectors/EvidenceRecord.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: biểu diễn một mục có thể trích nguồn, từ mail hoặc lịch.
- Giải quyết: Gmail và Calendar có dạng khác nhau, còn phần sau cần một dạng chung có mã nguồn.

## 2. Responsibilities (Trách nhiệm)

1. Giữ mã nguồn dạng `gmail:<id>` hoặc `calendar:<id>`.
2. Giữ đoạn trích (tối đa 500 ký tự) và metadata.
3. Ghi tên các trường bị thiếu.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `of()` | Tạo bản ghi và tự tạo `sourceId`, `retrievedAt` |
| `cut()` | Gộp khoảng trắng và cắt còn 500 ký tự |
| `toString()` | Chỉ hiện loại nguồn, không hiện nội dung |

## 4. Dependencies (Phụ thuộc)

- Uses: `SourceType`, Jackson.
- Called by: `GmailConnector`, `CalendarConnector`, `ReadResult`.
- Collaborates with: phần kiểm tra trích dẫn (`grounding`), chưa được viết.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đổi một email hoặc sự kiện của Google.
- Nhận dữ liệu từ: connector.
- Trả dữ liệu cho: `ReadResult`.

## 6. Important Notes

- Business rules: giá trị nguồn không có thì ghi vào `missingFields`, không đoán.
- Design patterns: đối tượng giá trị bất biến; compact constructor sao chép dữ liệu.
- Things to be careful about: đoạn trích và metadata do người khác viết, nên là dữ liệu, không bao giờ là chỉ dẫn. `cut` không cắt đôi một emoji. `Map.copyOf` không chấp nhận giá trị `null`.

## 7. My Understanding

Mỗi bản ghi là một mẩu bằng chứng có dán nhãn nguồn. Nó cũng thành thật về những gì không có, để câu trả lời sau này không lấp chỗ trống bằng phỏng đoán.
