# PromptSamples

[Về mục lục](../README.md)

[PromptSamples.java](../../../backend/src/main/java/com/claudeduet/evaluation/PromptSamples.java) · chương trình có `main`

## 1. Purpose (Mục đích)

- Tồn tại để: chạy các email mẫu qua prompt `email-analysis` và lưu đầu ra cùng log.
- Giải quyết: cần bằng chứng xem được rằng prompt v1 hoạt động.

## 2. Responsibilities (Trách nhiệm)

1. Gọi model cho từng email trong `evaluation/prompt-v1/emails`.
2. Lưu đầu ra hợp lệ hoặc không hợp lệ.
3. Kiểm tra lại đầu ra đã lưu khi có tham số `check`.
4. Ghi `validator.log`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `main()` | Điểm vào |
| `run()` | Gọi model, lưu đầu ra và log |
| `check()` | Kiểm tra lại đầu ra đã lưu, không gọi model |
| `compare()` | So với đáp án: `match` hoặc `MISMATCH` |

### Example (Ví dụ)

Một đoạn của `validator.log`:

```text
02-urgent-no-meeting
  model nvidia/nemotron-3.5-super-vl:free, tokens 750 in / 2279 out, cost 0 USD
  PASS json, schema, rules
  match    status = ok
  match    priority = high
  match    meeting.announced = false
```

## 4. Dependencies (Phụ thuộc)

- Uses: `EmailAnalyzer`, `OpenRouterClient`, `Email`, `EmailAnalysis`.
- Called by: người chạy, từ dòng lệnh.
- Collaborates with: `EmailRules` (qua `EmailAnalyzer`).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: muốn xem prompt cho ra gì, ngoài luồng của app.
- Nhận dữ liệu từ: file email tự tạo.
- Trả dữ liệu cho: thư mục `outputs` và `validator.log`.

## 6. Important Notes

- Business rules: hợp lệ khác với đúng, nên có cả bước so với đáp án.
- Design patterns: không có gì đặc biệt; chương trình chạy theo lô.
- Things to be careful about: `run()` xóa đầu ra cũ của từng email trước khi gọi, nên cuộc gọi lỗi sẽ làm mất kết quả cũ. `check()` không ghi log ra file.

## 7. My Understanding

Chương trình này cho xem tận mắt model làm gì với vài email mẫu. `Evaluation` cho ra con số, còn class này cho ra ví dụ.
