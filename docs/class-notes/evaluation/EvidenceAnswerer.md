# EvidenceAnswerer

[Về mục lục](../README.md)

[EvidenceAnswerer.java](../../../backend/src/main/java/com/claudeduet/evaluation/EvidenceAnswerer.java) · class

## 1. Purpose (Mục đích)

- Tồn tại để: trả lời một câu hỏi bằng một lần gọi model, dựa trên email và sự kiện cho sẵn.
- Giải quyết: tạo mốc đơn giản (baseline) để sau này so sánh với agent.

## 2. Responsibilities (Trách nhiệm)

1. Điền prompt `evidence-answer`.
2. Buộc câu trả lời phải nêu nguồn có thật.
3. Buộc nêu đúng các nguồn không đọc được.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `answer()` | Gọi model, trả `Outcome<Answer>` |
| `check()` | Kiểm tra câu trả lời, không gọi model |
| `ids()` | Mã của mọi email và sự kiện đã cho |
| `Answer.found()` | Đúng khi trạng thái là `answered` |

### Example (Ví dụ)

```text
Câu hỏi: What time does the Project Alpha planning start today?
Sự kiện: calendar:e1, "Project Alpha planning", 10:00 đến 11:00
```

```json
{ "status": "answered", "answer": "10:00", "source_ids": ["calendar:e1"], "missing_sources": [] }
```

Nếu nêu `calendar:e9` thì bị từ chối: `source_ids names an entry that was not given`.

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient`, `CheckedCall`, `PromptTemplate`, `OutputValidator`.
- Called by: `EvaluationTask.QuestionTask`, `AttackEvaluation` (qua `QuestionTask`); `CaseSet` dùng `SOURCES` và `ids()`.
- Collaborates with: `Question` và `Answer` (record bên trong).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đo loại việc "câu hỏi" và đo tấn công. App không dùng nó.
- Nhận dữ liệu từ: case tự tạo.
- Trả dữ liệu cho: `SavedAnswers`.

## 6. Important Notes

- Business rules: không tìm thấy thì `not_found` và không có nguồn; có câu trả lời thì phải có nguồn (nguyên tắc IV).
- Design patterns: cùng cấu trúc với `RequestAnalyzer`; baseline.
- Things to be careful about: email được đưa vào prompt dạng JSON, để chữ trong một email không giả làm một email khác.

## 7. My Understanding

Đây là cách làm đơn giản nhất: đưa hết dữ liệu vào một prompt và hỏi. Cách phức tạp hơn chỉ đáng dùng nếu nó thắng được cách này.
