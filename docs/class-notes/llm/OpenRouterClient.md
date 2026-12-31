# OpenRouterClient

[Về mục lục](../README.md)

[OpenRouterClient.java](../../../backend/src/main/java/com/claudeduet/llm/OpenRouterClient.java) · `@Component`, cài đặt `ModelClient`

## 1. Purpose (Mục đích)

- Tồn tại để: gọi API OpenRouter và yêu cầu câu trả lời theo JSON schema.
- Giải quyết: gom mọi chi tiết HTTP, chọn model và phân loại lỗi vào một chỗ.

## 2. Responsibilities (Trách nhiệm)

1. Chọn model theo loại việc, từ cấu hình.
2. Gửi request với schema, giới hạn token và timeout.
3. Đọc nội dung, token, chi phí.
4. Đổi mọi lỗi thành `ModelException` an toàn, kèm `Retry-After` nếu có.
5. Giữ một `CircuitBreaker` cho mỗi model, và không gọi model đang tạm nghỉ.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `complete()` | Hỏi `CircuitBreaker`, gọi một lần, rồi báo kết quả cho nó |
| `send()` | Gọi `/chat/completions` một lần |
| `longestAttempt()` | Timeout kết nối cộng timeout đọc |
| `modelId()` | Routing, chọn Skill, tra cứu đơn giản, viết thư trả lời, viết email mới, đọc cuộc họp và đọc sự kiện người dùng tả dùng model routing, email có thể dùng model riêng, còn lại dùng mặc định |
| `requireConfigured()` | Dừng sớm nếu thiếu API key hoặc model |
| `read()` | Đọc câu trả lời; phát hiện bị cắt, bị từ chối, rỗng |
| `failure()` | Đổi mã HTTP thành lý do lỗi |

### Example (Ví dụ)

Phần chính của request gửi tới `/chat/completions`:

```json
{
  "model": "upstage/solar-mini-4-5",
  "messages": [ { "role": "system", "content": "…" }, { "role": "user", "content": "…" } ],
  "max_tokens": 4000,
  "response_format": {
    "type": "json_schema",
    "json_schema": { "name": "lookup_answer", "strict": true, "schema": { "…": "…" } }
  },
  "provider": { "require_parameters": true, "zdr": true, "data_collection": "deny" }
}
```

`zdr` và `data_collection` có ở **mọi** prompt, trừ ba prompt không bao giờ chứa email thật: `skill_selection`, `email_analysis` và `evidence_answer`. Prompt mới vì vậy được bảo vệ sẵn, kể cả khi quên khai báo.

| Prompt | Model mặc định |
|---|---|
| `request_analysis`, `skill_selection`, `lookup_arguments`, `lookup_answer`, `review_scope`, `reply_writing`, `email_writing`, `meeting_reading` | `anthropic/claude-haiku-5.5`, qua `OPENROUTER_MODEL_ROUTING` |
| `agent_plan`, `agent_step`, `agent_summary`, `agent_answer`, `email_ranking`, `brief_writing`, `hourly_update`, `worker_step`, `worker_findings`, `review_pairs` | `upstage/solar-mini-4-5`, qua `OPENROUTER_MODEL_AGENT` |
| `email_analysis` | model riêng nếu có đặt, không thì model mặc định |

Với agent, request có thêm danh sách tool:

```json
{ "tools": [ { "type": "function", "function": { "name": "gmail_get_message", "strict": true, "parameters": { "…": "…" } } } ],
  "tool_choice": "auto", "parallel_tool_calls": true }
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RestClient`, các cài đặt `app.llm.*`, `ModelException`, `CircuitBreaker`, `Backoff` (đọc `Retry-After`).
- Called by: `BudgetedCall`, qua `ModelClient`; các chương trình trong `evaluation`.
- Collaborates with: dịch vụ OpenRouter.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: `BudgetedCall` cần câu trả lời thật.
- Nhận dữ liệu từ: tin nhắn đã render và schema.
- Trả dữ liệu cho: `BudgetedCall`.

## 6. Important Notes

- Business rules: chỉ cấu hình chọn model, không phải yêu cầu hay câu trả lời (ADR 0009). Cuộc gọi lỗi không được chuyển sang model khác. Model này tạm nghỉ không chặn model kia. Prompt có nội dung email thật (`lookup_answer`) chỉ được gửi tới nhà cung cấp không giữ dữ liệu; nếu không có thì báo lỗi, không gửi. Lỗi như 400 hay 401 cho thấy model vẫn liên lạc được, nên không tính vào chuỗi lỗi.
- Design patterns: Adapter cho API bên ngoài.
- Things to be careful about: chỉ dùng lời gọi tool khi model dừng với lý do `tool_calls`; câu trả lời bị cắt thì bỏ cả lời gọi tool trong đó. OpenRouter có thể báo lỗi bên trong một response 200. Không đưa nội dung lỗi gốc vào thông báo, vì nó có thể lặp lại prompt. App vẫn khởi động khi thiếu key; lỗi chỉ xuất hiện khi gọi.

## 7. My Understanding

Đây là bản cài đặt thật của `ModelClient`. Nó biết cách nói chuyện với OpenRouter và đổi mọi kiểu trục trặc thành vài lý do dễ hiểu, không làm lộ dữ liệu.
