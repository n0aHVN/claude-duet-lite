# EmailRules

[Về mục lục](../README.md)

[EmailRules.java](../../../backend/src/main/java/com/claudeduet/llm/EmailRules.java) · `final class` tiện ích

## 1. Purpose (Mục đích)

- Tồn tại để: kiểm tra các luật nghiệp vụ của bản ghi email.
- Giải quyết: schema không kiểm tra được "trích dẫn có thật" hay "giờ kết thúc sau giờ bắt đầu".

## 2. Responsibilities (Trách nhiệm)

1. Kiểm tra câu trích dẫn có trong tiêu đề hoặc nội dung.
2. Kiểm tra ngày, giờ và múi giờ của cuộc họp.
3. Kiểm tra `cannot_extract` thì mọi giá trị khác phải là `unknown`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `check()` | Trả danh sách luật bị vi phạm; rỗng là đạt |
| `checkFindings()` | Luật khi trạng thái là `ok` |
| `checkNothingFound()` | Luật khi trạng thái là `cannot_extract` |
| `checkMeeting()` | Luật cho cuộc họp |
| `occursIn()` | Tìm trích dẫn trong email |

### Example (Ví dụ)

Email viết: "We start at 10:30 instead."

| Model trả về | Lỗi |
|---|---|
| `evidence_quote`: "It starts at 10:30" | `evidence_quote is not an exact quote from the subject or body` |
| `start_time` 10:30, `end_time` 10:00 | `meeting.end_time must be after meeting.start_time` |
| `date`: `2026-02-30` | `meeting.date is not a real date in the form YYYY-MM-DD` |

## 4. Dependencies (Phụ thuộc)

- Uses: `EmailAnalysis`, `Email`, `PromptTemplate.unescape`.
- Called by: `EmailAnalyzer`.
- Collaborates with: `OutputValidator` (chạy nó ở bước `RULES`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: câu trả lời đã đúng schema.
- Nhận dữ liệu từ: `EmailAnalyzer`.
- Trả dữ liệu cho: `OutputValidator`; lỗi được gửi lại model để sửa.

## 6. Important Notes

- Business rules: phải có trích dẫn nguyên văn; cuộc họp có giờ thì phải có múi giờ IANA.
- Design patterns: hàm tĩnh không có trạng thái.
- Things to be careful about: so sánh bỏ qua khác biệt về khoảng trắng và dạng Unicode, cần cho tiếng Việt. Ngày dùng `ResolverStyle.STRICT`, nên 30/02 bị từ chối.

## 7. My Understanding

Đây là phần chống bịa: model phải trích đúng chữ trong email và đưa ra ngày giờ có thật. Câu lỗi viết rõ ràng vì model sẽ đọc nó để sửa.
