# ModelCallListener

[Về mục lục](../README.md)

[ModelCallListener.java](../../../backend/src/main/java/com/claudeduet/llm/ModelCallListener.java) · `@FunctionalInterface`

## 1. Purpose (Mục đích)

- Tồn tại để: báo cho bên ngoài về mỗi lần gọi model.
- Giải quyết: package `llm` không phải biết gì về database mà vẫn ghi vết được.

## 2. Responsibilities (Trách nhiệm)

1. Định nghĩa sự kiện `ModelCall`: prompt, model, trạng thái, mã lỗi, thời gian, số thứ tự của lần thử, và bước của agent nếu có.
2. Định nghĩa trạng thái `VALID`, `INVALID`, `FAILED`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `onCall()` | Được gọi sau mỗi lần gọi model |
| `NONE` | Listener không làm gì, cho cuộc gọi không thuộc run nào |

### Example (Ví dụ)

```text
ModelCall(prompt = request-analysis v1, model = "upstage/solar-mini-4-5",
          status = VALID, errorCode = null, durationMs = 1782, number = 1, step = null)
```

Khi model trả lời sai luật: `status = INVALID`, `errorCode = "RULES"`. Khi quá tải: `status = FAILED`, `errorCode = "RATE_LIMITED"`.

## 4. Dependencies (Phụ thuộc)

- Uses: `PromptTemplate`, `ModelClient.Reply`.
- Called by: `BudgetedCall`.
- Collaborates with: `ModelCallRecorder` (tạo listener ghi database), `evaluation` (dùng `NONE`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: một lần gọi model kết thúc, dù đạt, sai hay lỗi. Mỗi lần thử lại cũng được báo riêng.
- Nhận dữ liệu từ: `BudgetedCall`.
- Trả dữ liệu cho: không trả gì.

## 6. Important Notes

- Business rules: cả lần gọi lỗi cũng phải được báo, vì vẫn có thể tốn tiền.
- Design patterns: Observer; Null Object (`NONE`).
- Things to be careful about: `reply` có thể chứa nội dung email, nên không lưu hoặc log nguyên cả object.

## 7. My Understanding

Nó là "chuông báo" reo sau mỗi lần gọi model. Ai quan tâm thì lắng nghe, còn `llm` không cần biết đó là ai.
