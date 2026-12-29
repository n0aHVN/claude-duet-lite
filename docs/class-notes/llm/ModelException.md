# ModelException

[Về mục lục](../README.md)

[ModelException.java](../../../backend/src/main/java/com/claudeduet/llm/ModelException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo rằng cuộc gọi model không cho câu trả lời dùng được.
- Giải quyết: thay nhiều lỗi HTTP khác nhau bằng vài lý do rõ ràng, có thông báo an toàn.

## 2. Responsibilities (Trách nhiệm)

1. Giữ lý do: `NOT_CONFIGURED`, `REJECTED`, `RATE_LIMITED`, `REFUSED`, `CUT_OFF`, `UNAVAILABLE`, `CIRCUIT_OPEN` (model đang tạm nghỉ), `OUT_OF_TIME` (run không còn đủ thời gian), `STEP_LIMIT`, `TOKEN_LIMIT`, `COST_LIMIT` (cuộc gọi tiếp theo sẽ vượt giới hạn nên không được gọi), `UNKNOWN_STOP`.
2. Giữ token và chi phí của câu trả lời hỏng, nếu có.
3. Cho biết lỗi có tạm thời không, và nhà cung cấp yêu cầu chờ bao lâu.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getReason()` | Lý do |
| `getReply()` | Model, token, chi phí, không có nội dung; có thể `null` |
| `isTemporary()` | Đúng với `RATE_LIMITED` và `UNAVAILABLE`: chỉ hai lỗi này được thử lại |
| `getRetryAfter()` | Thời gian chờ mà nhà cung cấp yêu cầu; có thể `null` |

### Example (Ví dụ)

Nhà cung cấp trả 429 với `Retry-After: 20`:

```text
getReason()     → RATE_LIMITED
isTemporary()   → true, nên CheckedCall được thử lại
getRetryAfter() → 20 giây
getMessage()    → Too many requests to the model (429)
```

`REJECTED` (ví dụ sai API key) có `isTemporary()` là `false`.

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient.Reply`.
- Called by: `OpenRouterClient` ném ra; `BudgetedCall` ném `OUT_OF_TIME`.
- Collaborates with: `BudgetedCall` (báo listener, thử lại hoặc ném tiếp), `RunService` (kết thúc run `MODEL_FAILED` hoặc `OUT_OF_TIME`), `evaluation`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: thiếu cấu hình, lỗi mạng, bị từ chối hoặc câu trả lời bị cắt.
- Nhận dữ liệu từ: `OpenRouterClient`.
- Trả dữ liệu cho: `RunService`, và thông báo tới người dùng.

## 6. Important Notes

- Business rules: thông báo được phép hiện cho người dùng, nên không chứa key, prompt hay nội dung email.
- Design patterns: exception có mã lý do.
- Things to be careful about: đây không phải trường hợp "trả lời sai schema"; trường hợp đó nằm trong `Outcome`.

## 7. My Understanding

Lỗi này nghĩa là "model không trả lời được", khác với "model trả lời sai". Nó vẫn mang theo chi phí, vì câu trả lời hỏng cũng tốn token.
