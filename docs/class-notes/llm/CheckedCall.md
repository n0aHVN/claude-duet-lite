# CheckedCall

[Về mục lục](../README.md)

[CheckedCall.java](../../../backend/src/main/java/com/claudeduet/llm/CheckedCall.java) · class generic `CheckedCall<T>`

## 1. Purpose (Mục đích)

- Tồn tại để: gọi model với một prompt, kiểm tra câu trả lời, và cho sửa đúng một lần.
- Giải quyết: câu trả lời của model có thể sai định dạng; mọi nơi gọi model cần cùng một cách xử lý.

## 2. Responsibilities (Trách nhiệm)

1. Tạo tin nhắn từ `PromptTemplate` và gọi `ModelClient`.
2. Kiểm tra bằng `OutputValidator`; nếu sai thì gửi lại kèm danh sách lỗi.
3. Dừng sau tối đa 2 lần.
4. Báo mỗi lần gọi cho `ModelCallListener`, kể cả lần lỗi.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `run()` | Vòng lặp gọi, kiểm tra, sửa; trả `Outcome<T>` |
| `call()` | Một lần gọi: đo thời gian, kiểm tra, báo listener |
| `Outcome.valid()` | Câu trả lời cuối có hợp lệ không |
| `Outcome.value()` | Giá trị đã kiểm tra, hoặc `null` |

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient`, `PromptTemplate`, `OutputValidator`, `ModelCallListener`.
- Called by: `RequestAnalyzer`, `EmailAnalyzer`, `SkillSelector`, `EvidenceAnswerer`.
- Collaborates with: `ModelCallRecorder` (một listener).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: bất cứ phần nào cần một câu trả lời có cấu trúc.
- Nhận dữ liệu từ: class gọi nó: giá trị cho prompt và luật nghiệp vụ.
- Trả dữ liệu cho: class gọi nó, dạng `Outcome` với mọi lần thử.

## 6. Important Notes

- Business rules: tối đa một lần sửa (constitution, nguyên tắc III).
- Design patterns: composition; truyền luật vào dưới dạng `Function`; Result object (`Outcome`).
- Things to be careful about: hai loại thất bại khác nhau. Câu trả lời sai hai lần thì `value()` là `null`; cuộc gọi lỗi thì ném `ModelException` và không thử lại.

## 7. My Understanding

Đây là "người gác cổng" giữa app và model. Nó hỏi, chấm, trả bài lại một lần để sửa, rồi dừng.
