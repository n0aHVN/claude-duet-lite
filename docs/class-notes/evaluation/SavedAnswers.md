# SavedAnswers

[Về mục lục](../README.md)

[SavedAnswers.java](../../../backend/src/main/java/com/claudeduet/evaluation/SavedAnswers.java) · class có trạng thái

## 1. Purpose (Mục đích)

- Tồn tại để: lưu câu trả lời thô của một lần đo vào một file.
- Giải quyết: chấm lại không tốn tiền, và chạy tiếp được sau khi bị dừng.

## 2. Responsibilities (Trách nhiệm)

1. Gọi model cho các đầu vào, tối đa 4 cuộc gọi song song.
2. Lưu file sau mỗi câu trả lời, kể cả lỗi.
3. Dùng fingerprint để biết câu trả lời còn khớp với prompt và đầu vào không.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `measure()` | Hỏi tất cả, hoặc chỉ phần còn thiếu |
| `measured()` | Có câu trả lời dùng được không |
| `get()` | Lấy câu trả lời đã lưu |
| `cause()` | Vì sao chưa đo được |
| `fingerprint()` | Hash của prompt và đầu vào |

### Example (Ví dụ)

Một mục trong `answers.json`:

```json
{
  "case": "route-list-meetings",
  "fingerprint": "5c0e…",
  "asked_at": "2026-12-24T03:16:22Z",
  "answers": [ {
    "content": "{ \"intent\": \"LOOKUP\", … }",
    "model": "upstage/solar-mini-4-5",
    "input_tokens": 1294,
    "output_tokens": 87,
    "cost_usd": 0.00004926
  } ],
  "failure": null
}
```

Sửa prompt thì `fingerprint` khác đi, nên câu trả lời cũ không còn được chấm.

## 4. Dependencies (Phụ thuộc)

- Uses: `EvaluationTask`, Jackson, thread pool.
- Called by: `Evaluation`, `AttackEvaluation`.
- Collaborates with: `EvaluationReport`, `AttackReport` (đọc `Saved` và `RawAnswer`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: pha đo (ghi) và pha báo cáo (đọc).
- Nhận dữ liệu từ: `EvaluationTask.run()`.
- Trả dữ liệu cho: `answers.json` và phần chấm.

## 6. Important Notes

- Business rules: câu trả lời cho prompt cũ không bao giờ được chấm. Cuộc gọi lỗi là "chưa đo", không phải "sai".
- Design patterns: cache theo nội dung (content hash); checkpoint.
- Things to be careful about: `save` là `synchronized` vì nhiều thread cùng ghi. Đổi nhãn không đổi fingerprint, nên không phải hỏi lại model.

## 7. My Understanding

Nó giữ lại bài làm của model. Đề hoặc prompt đổi thì bài cũ bị bỏ, còn đáp án đổi thì chỉ cần chấm lại.
