# ModelCallRecorder

[Về mục lục](../README.md)

[ModelCallRecorder.java](../../../backend/src/main/java/com/claudeduet/observability/ModelCallRecorder.java) · `@Component` (package `observability`)

## 1. Purpose (Mục đích)

- Tồn tại để: ghi lại mỗi lần gọi model của một run.
- Giải quyết: biết model nào, prompt nào, tốn bao nhiêu, mà không lưu nội dung.

## 2. Responsibilities (Trách nhiệm)

1. Tạo listener gắn với một run.
2. Lưu một span `MODEL_CALL` cho mỗi lần gọi, kể cả lần thử lại, với số thứ tự `try`.
3. Cộng token và chi phí vào run.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `forRun()` | Trả `ModelCallListener` cho một mã run |
| `record()` | Lưu span và cộng tổng, trong một transaction |

### Example (Ví dụ)

`sanitized_args` của một span:

```json
{
  "prompt_version": "v1",
  "prompt_sha256": "69ca88755bca…",
  "model": "upstage/solar-mini-4-5",
  "try": 1,
  "input_tokens": 1294,
  "output_tokens": 87,
  "cost_usd": 0.00004926
}
```

Với agent, span có thêm `step` (bước thứ mấy) và `stop_reason` (vì sao model dừng). Không có câu hỏi, prompt hay câu trả lời.

## 4. Dependencies (Phụ thuộc)

- Uses: `SpanRepository`, `RunRepository`, `TransactionTemplate`.
- Called by: `RunService`, `DirectLookup` và `AgentLoop` lấy listener; `BudgetedCall` gọi listener đó.
- Collaborates with: `ModelCallListener`, `PromptTemplate` (version và hash).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: ngay sau mỗi lần gọi model, kể cả lần lỗi.
- Nhận dữ liệu từ: `BudgetedCall`, dạng `ModelCall`.
- Trả dữ liệu cho: bảng `span` và `run`.

## 6. Important Notes

- Business rules: không lưu prompt, yêu cầu, email hay câu trả lời.
- Design patterns: Observer (phía lắng nghe).
- Things to be careful about: span và tổng nằm chung một transaction, nên không lệch nhau. Khi thêm chi tiết mới, đừng đưa `reply.content()` vào.

## 7. My Understanding

Đây là đồng hồ đo của app. Mỗi lần gọi model nó ghi số đo, nhưng không ghi cuộc nói chuyện.
