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
4. Đổi mọi lỗi thành `ModelException` an toàn.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `complete()` | Gọi `/chat/completions` một lần |
| `modelId()` | Routing và chọn Skill dùng model riêng, email có thể dùng model riêng, còn lại dùng mặc định |
| `requireConfigured()` | Dừng sớm nếu thiếu API key hoặc model |
| `read()` | Đọc câu trả lời; phát hiện bị cắt, bị từ chối, rỗng |
| `failure()` | Đổi mã HTTP thành lý do lỗi |

## 4. Dependencies (Phụ thuộc)

- Uses: `RestClient`, các cài đặt `app.llm.*`, `ModelException`.
- Called by: `CheckedCall`, qua `ModelClient`; các chương trình trong `evaluation`.
- Collaborates with: dịch vụ OpenRouter.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: `CheckedCall` cần câu trả lời thật.
- Nhận dữ liệu từ: tin nhắn đã render và schema.
- Trả dữ liệu cho: `CheckedCall`.

## 6. Important Notes

- Business rules: chỉ cấu hình chọn model, không phải yêu cầu hay câu trả lời (ADR 0009). Cuộc gọi lỗi không được chuyển sang model khác.
- Design patterns: Adapter cho API bên ngoài.
- Things to be careful about: OpenRouter có thể báo lỗi bên trong một response 200. Không đưa nội dung lỗi gốc vào thông báo, vì nó có thể lặp lại prompt. App vẫn khởi động khi thiếu key; lỗi chỉ xuất hiện khi gọi.

## 7. My Understanding

Đây là bản cài đặt thật của `ModelClient`. Nó biết cách nói chuyện với OpenRouter và đổi mọi kiểu trục trặc thành vài lý do dễ hiểu, không làm lộ dữ liệu.
