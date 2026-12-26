# ModelClient

[Về mục lục](../README.md)

[ModelClient.java](../../../backend/src/main/java/com/claudeduet/llm/ModelClient.java) · `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: định nghĩa cách gửi tin nhắn tới model và nhận chữ về.
- Giải quyết: phần còn lại của app không phụ thuộc OpenRouter, và test dùng được model giả.

## 2. Responsibilities (Trách nhiệm)

1. Định nghĩa `Message` (vai trò, nội dung) và `Reply` (nội dung, model, token, chi phí).
2. Định nghĩa một lần gọi model.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `complete()` | Gửi một lần, trả câu trả lời chưa kiểm tra |
| `modelId()` | Model sẽ được hỏi cho schema này; mặc định `"unknown"` |
| `longestAttempt()` | Một lần gọi có thể kéo dài tối đa bao lâu; mặc định 0 |

### Example (Ví dụ)

```text
complete(
  [ Message("system", "<role> …"), Message("user", "<instructions> …") ],
  "request_analysis",
  schema)
→ Reply(content = "{ \"intent\": \"LOOKUP\", … }", modelId = "upstage/solar-mini-4-5",
        inputTokens = 1294, outputTokens = 87, costUsd = 0.00004926)
```

## 4. Dependencies (Phụ thuộc)

- Uses: không có class nào của dự án.
- Called by: `CheckedCall`.
- Collaborates with: `OpenRouterClient` (bản thật), `FakeModel` (bản giả trong test).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: cần câu trả lời của model.
- Nhận dữ liệu từ: `CheckedCall`: tin nhắn, tên schema, schema.
- Trả dữ liệu cho: `CheckedCall`, dạng `Reply`.

## 6. Important Notes

- Business rules: chỉ thử một lần; `CheckedCall` quyết định có thử lại không.
- Design patterns: Strategy, đồng thời là "port" cho dịch vụ bên ngoài.
- Things to be careful about: `costUsd` là `null` khi nhà cung cấp không báo; `null` khác 0.

## 7. My Understanding

Interface này là ổ cắm chung cho model. App chỉ biết ổ cắm, còn cắm OpenRouter hay model giả đều được.
