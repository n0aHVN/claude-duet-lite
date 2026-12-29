# CaseSet

[Về mục lục](../README.md)

[CaseSet.java](../../../backend/src/main/java/com/claudeduet/evaluation/CaseSet.java) · `final class`

## 1. Purpose (Mục đích)

- Tồn tại để: đọc và kiểm tra các case có nhãn.
- Giải quyết: nhãn sai sẽ cho số đo sai, nên cả bộ phải đúng trước khi dùng.

## 2. Responsibilities (Trách nhiệm)

1. Đọc `email.json`, `route.json`, `question.json`.
2. Kiểm tra mã, trường, nhãn, tag và kết quả mong đợi.
3. Đánh dấu case `holdout` và case không trả lời được.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `load()` | Đọc và kiểm tra cả bộ |
| `checkEmail()`, `checkRoute()`, `checkQuestion()` | Luật riêng; trả đúng nếu kết quả đúng là "không trả lời" |
| `texts()` | Đổi danh sách JSON thành `Set` |

### Example (Ví dụ)

Một case trong `evaluation/cases/route.json`:

```json
{
  "id": "route-list-meetings",
  "split": "tuning",
  "tags": [],
  "answerable": true,
  "note": "one read of one source",
  "input": { "request": "Show my calendar events for tomorrow" },
  "expected": { "pattern": "DIRECT_TOOL" }
}
```

Case hỏi tiếp có thêm `conversation` trong `input`, mỗi lượt gồm `request`, `reply`, `asks` và `items`.

Nếu ghi `"split": "test"`, cả bộ bị từ chối: `Case route-list-meetings: split must be tuning or holdout`.

## 4. Dependencies (Phụ thuộc)

- Uses: Jackson, `RoutePattern`, `EvidenceAnswerer` (tên nguồn và mã).
- Called by: `Evaluation`; `AttackSet` và `EvaluationTask` dùng `texts()`.
- Collaborates with: `EvaluationReport` (đọc `Case`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đầu mỗi lần đo và mỗi lần báo cáo.
- Nhận dữ liệu từ: `evaluation/cases`.
- Trả dữ liệu cho: `Evaluation`, dạng `List<Case>`.

## 6. Important Notes

- Business rules: `answerable` phải khớp với kết quả mong đợi; nguồn không đọc được thì phải không có mục nào.
- Design patterns: kiểm tra fail-fast.
- Things to be careful about: constitution yêu cầu ít nhất 20 case và 10% không trả lời được; class này không kiểm tra hai con số đó. Chỉ dùng dữ liệu tự tạo, vì repo công khai.

## 7. My Understanding

Đây là người soát đề thi. Đề có lỗi thì không cho thi, vì điểm từ đề sai còn tệ hơn không có điểm.
