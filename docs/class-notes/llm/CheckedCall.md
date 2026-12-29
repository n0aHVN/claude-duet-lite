# CheckedCall

[Về mục lục](../README.md)

[CheckedCall.java](../../../backend/src/main/java/com/claudeduet/llm/CheckedCall.java) · class generic `CheckedCall<T>`

## 1. Purpose (Mục đích)

- Tồn tại để: gọi model với một prompt, kiểm tra câu trả lời, và cho sửa đúng một lần.
- Giải quyết: câu trả lời của model có thể sai định dạng; mọi nơi gọi model cần cùng một cách xử lý.

## 2. Responsibilities (Trách nhiệm)

1. Tạo tin nhắn từ `PromptTemplate` và gọi `ModelClient`.
2. Kiểm tra bằng `OutputValidator`; nếu sai thì gửi lại kèm danh sách lỗi.
3. Dừng sau tối đa 2 câu trả lời.
4. Giao việc gọi, thử lại và ghi nhận cho `BudgetedCall`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `run()` | Vòng lặp gọi, kiểm tra, sửa; trả `Outcome<T>`. Không truyền `RunBudget` thì dùng giới hạn mặc định |
| `runAfter()` | Câu trả lời cuối của agent: prompt được nối sau những gì đã đọc, và model không được gọi tool nữa |
| `Outcome.valid()` | Câu trả lời cuối có hợp lệ không |
| `Outcome.value()` | Giá trị đã kiểm tra, hoặc `null` |

### Example (Ví dụ)

Câu trả lời đầu sai, câu sửa thì đúng:

```text
Lần 1  → { "intent": "UNCLEAR", "question": "none", … }     INVALID (RULES)
Gửi lại câu sai cùng với:
         A program checked your answer and found these errors:
         - question must be given when intent is UNCLEAR
         Return the whole corrected JSON object. The rules and the data have not changed.
Lần 2  → { "intent": "UNCLEAR", "question": "Which meeting do you mean?", … }     VALID
```

`Outcome` có 2 attempt, `valid()` là `true`. Nếu lần 2 vẫn sai thì `value()` là `null`.

## 4. Dependencies (Phụ thuộc)

- Uses: `BudgetedCall`, `PromptTemplate`, `OutputValidator`.
- Called by: `RequestAnalyzer`, `EmailAnalyzer`, `SkillSelector`, `EntryAnswerer`, `DirectLookup`, `AgentLoop`, và `EvidenceAnswerer` khi đánh giá.
- Collaborates with: `ModelCallRecorder` (một listener).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: bất cứ phần nào cần một câu trả lời có cấu trúc.
- Nhận dữ liệu từ: class gọi nó: giá trị cho prompt và luật nghiệp vụ.
- Trả dữ liệu cho: class gọi nó, dạng `Outcome` với mọi lần thử.

## 6. Important Notes

- Business rules: tối đa một lần sửa (constitution, nguyên tắc III). Sửa câu trả lời không phải là thử lại. Chỉ bắt đầu gọi khi còn đủ thời gian cho lần gọi lâu nhất; không đủ thì ném `OUT_OF_TIME`, hoặc bỏ qua lần sửa.
- Design patterns: composition; truyền luật vào dưới dạng `Function`; Result object (`Outcome`).
- Things to be careful about: hai loại thất bại khác nhau. Câu trả lời sai hai lần thì `value()` là `null`; cuộc gọi lỗi thì ném `ModelException`, sau khi đã hết lượt thử lại nếu lỗi là tạm thời. Số thứ tự `try` đếm tiếp qua cả lần sửa.

## 7. My Understanding

Đây là "người gác cổng" giữa app và model. Nó hỏi, gọi lại nếu đường dây bận, chấm, trả bài lại một lần để sửa, rồi dừng.
