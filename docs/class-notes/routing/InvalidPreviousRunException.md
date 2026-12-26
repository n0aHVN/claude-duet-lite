# InvalidPreviousRunException

[Về mục lục](../README.md)

[InvalidPreviousRunException.java](../../../backend/src/main/java/com/claudeduet/routing/InvalidPreviousRunException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo rằng `previousRunId` không dùng được.
- Giải quyết: gộp ba trường hợp thành một lỗi: run không tồn tại, của người khác, hoặc không kết thúc bằng câu hỏi.

## 2. Responsibilities (Trách nhiệm)

1. Mang một thông báo chung, không tiết lộ trường hợp nào đã xảy ra.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| Constructor | Đặt thông báo cố định |

### Example (Ví dụ)

```text
POST /api/runs { "request": "email", "previousRunId": "<id của một run đã trả lời xong>" }
→ 400 { "code": "INVALID_PREVIOUS_RUN" }
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RuntimeException`.
- Called by: `RunService.earlier()` ném ra.
- Collaborates with: `RunController`, nơi đổi nó thành 400 `INVALID_PREVIOUS_RUN`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: kiểm tra run trước, trước khi lưu run mới.
- Nhận dữ liệu từ: không có.
- Trả dữ liệu cho: `RunController`.

## 6. Important Notes

- Business rules: người dùng chỉ trả lời được câu hỏi của chính mình.
- Design patterns: exception theo nghiệp vụ.
- Things to be careful about: đừng tách thành nhiều lỗi khác nhau, vì như vậy người khác có thể dò xem một run có tồn tại không.

## 7. My Understanding

Lỗi này có nghĩa là "câu hỏi đó bạn không trả lời được". Nó cố ý không nói vì sao.
