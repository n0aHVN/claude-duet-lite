# RunController

[Về mục lục](../README.md)

[RunController.java](../../../backend/src/main/java/com/claudeduet/api/RunController.java) · `@RestController`

## 1. Purpose (Mục đích)

- Tồn tại để: nhận yêu cầu của người dùng qua `POST /api/runs`.
- Giải quyết: tách phần HTTP (kiểm tra đầu vào, mã lỗi, JSON) khỏi logic xử lý.

## 2. Responsibilities (Trách nhiệm)

1. Kiểm tra đầu vào: không rỗng, tối đa 2000 ký tự, không có ký tự NUL.
2. Gọi `ConversationService` với user lấy từ session.
3. Đổi kết quả thành JSON và đổi lỗi thành mã ngắn.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `start()` | Bắt đầu một run và trả kết quả khi run đã kết thúc |
| `resume()` | `POST /api/runs/{id}/resume`: chạy tiếp một run bị ngắt; 404 nếu không phải của user, 409 nếu run đang chạy |
| `route()` | Đổi `RouteDecision` thành DTO; giữ `null` nếu chưa chọn được pattern |
| `invalidRequest()` | Trả 400 `INVALID_REQUEST` |
| `invalidConversation()` | Trả 400 `INVALID_CONVERSATION` |

### Example (Ví dụ)

Yêu cầu gửi tới `POST /api/runs`:

```json
{ "request": "What is my latest email", "conversationId": null }
```

Câu trả lời:

```json
{
  "id": "6f1c…",
  "conversationId": "a90e…",
  "status": "COMPLETED",
  "stopReason": "ANSWERED",
  "reply": "Your latest email is from Lan …",
  "route": {
    "recommendedPattern": "DIRECT_TOOL",
    "selectedPattern": "DIRECT_TOOL",
    "workflow": null,
    "confidence": 0.95,
    "reason": "One read of one source is enough"
  },
  "sources": [
    { "position": 1, "type": "GMAIL", "line": "Email from Lan <lan@example.com>, \"Budget\", 2026-12-25 08:30" }
  ],
  "workers": [],
  "card": null
}
```

`workers` chỉ có nội dung sau một `MULTI_AGENT`: mỗi worker đã đọc gì, tìm được gì ([WorkerResponse](WorkerResponse.md)).

`card` chỉ có khi run đã viết một email để duyệt ([CardResponse](CardResponse.md)).

Tin nhắn tiếp theo gửi lại `"conversationId": "a90e…"`. `request` để trống thì nhận 400 `{ "code": "INVALID_REQUEST" }`.

## 4. Dependencies (Phụ thuộc)

- Uses: `ConversationService`, `ApprovalService`, `CardResponse`, `WorkerResponse`, `SessionUser`, `Run`, `RouteDecision`.
- Called by: trang chat, qua `startRun` trong `frontend/lib/api.ts`.
- Collaborates with: `InvalidConversationException`, `SecurityConfig`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: người dùng gửi một tin nhắn.
- Nhận dữ liệu từ: body JSON (`request`, `conversationId`) và session.
- Trả dữ liệu cho: frontend: trạng thái, lý do dừng, câu trả lời, pattern đã chọn.

## 6. Important Notes

- Business rules: user luôn lấy từ session, không bao giờ từ body.
- Design patterns: controller mỏng, DTO bằng `record`, `@ExceptionHandler`.
- Things to be careful about: cuộc gọi đồng bộ, có thể lâu vì phải chờ model. Không trả lỗi mặc định của Spring vì nó có thể lặp lại nội dung yêu cầu.

## 7. My Understanding

Đây là cửa vào của luồng chính. Nó kiểm tra yêu cầu có hợp lệ không, giao cho `ConversationService`, rồi đóng gói kết quả thành JSON.
