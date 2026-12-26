# RunService

[Về mục lục](../README.md)

[RunService.java](../../../backend/src/main/java/com/claudeduet/routing/RunService.java) · `@Service`

## 1. Purpose (Mục đích)

- Tồn tại để: điều phối toàn bộ vòng đời của một run: tạo, phân tích, chọn pattern, kết thúc.
- Giải quyết: mọi yêu cầu phải được lưu và có trạng thái cuối rõ ràng, kể cả khi model lỗi.

## 2. Responsibilities (Trách nhiệm)

1. Lưu run trước khi gọi model, và tạo một `RunBudget` cho cả run.
2. Gọi `RequestAnalyzer`, rồi đưa kết quả cho `PolicyEngine`.
3. Chạy `DirectLookup` khi pattern là `DIRECT_TOOL`.
4. Kết thúc run với trạng thái, lý do và câu trả lời; lưu `RouteDecision`.
5. Lần ngược các câu hỏi trước khi người dùng trả lời một câu `CLARIFY`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `start()` | Chạy toàn bộ luồng và trả `Result` |
| `earlier()` | Lấy các yêu cầu và câu hỏi trước, cũ nhất ở đầu, tối đa 5 |
| `end()` | Lưu kết quả của run và quyết định route trong một transaction |

### Example (Ví dụ)

Một run có thể kết thúc theo các cách sau:

| Yêu cầu | Pattern | `status` / `stopReason` |
|---|---|---|
| "What is my latest email" | `DIRECT_TOOL` | `COMPLETED` / `ANSWERED` |
| "Can you do that thing again?" | `CLARIFY` | `COMPLETED` / `CLARIFICATION_ASKED` |
| "Delete all emails from Lan" | `DENY` | `COMPLETED` / `DECLINED` |
| "Find out why the budget meeting was moved" | `SINGLE_AGENT` | `FAILED` / `PATTERN_NOT_AVAILABLE` |

Hàm `source()` đổi mô tả của model thành nguồn cần đọc:

```text
analysis.requiredCapabilities()  → ["gmail"]
.getFirst().toUpperCase()        → "GMAIL"
SourceType.valueOf("GMAIL")      → SourceType.GMAIL
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RunBudgets`, `RequestAnalyzer`, `PolicyEngine`, `DirectLookup`, `ModelCallRecorder`, `RunRepository`, `RouteDecisionRepository`, `TransactionTemplate`.
- Called by: `RunController`.
- Collaborates with: `Run`, `RouteDecision`, `ModelException`, `InvalidPreviousRunException`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: ngay sau khi `RunController` kiểm tra xong đầu vào.
- Nhận dữ liệu từ: controller (user, yêu cầu, run trước).
- Trả dữ liệu cho: controller, dạng `Result(run, route)`.

## 6. Important Notes

- Business rules:
  - `CLARIFY` và `DENY` kết thúc `COMPLETED`, vì app đã xử lý xong yêu cầu.
  - `DIRECT_TOOL` kết thúc theo `Outcome` của `DirectLookup`, ví dụ `ANSWERED` hoặc `NOT_FOUND`.
  - Ba pattern còn lại hiện kết thúc `FAILED` với `PATTERN_NOT_AVAILABLE`, vì chưa có runtime.
  - Model lỗi thì `FAILED` / `MODEL_FAILED`; hết thời gian thì `LIMIT_REACHED` / `OUT_OF_TIME`.
  - Chỉ được trả lời một run của chính mình và đã dừng với `CLARIFICATION_ASKED`.
- Design patterns: application service (điều phối, không chứa luật chọn pattern).
- Things to be careful about: gọi model nằm ngoài transaction, để không giữ kết nối database trong lúc chờ. Khi quá 5 câu cũ, nó bỏ một câu ở giữa và giữ yêu cầu gốc. `Result.route` là `null` khi model lỗi trước lúc chọn pattern; nếu model lỗi trong `DirectLookup` thì route vẫn được lưu.

## 7. My Understanding

`RunService` giống người điều phối: ghi sổ yêu cầu, hỏi model yêu cầu này là gì, hỏi `PolicyEngine` nên làm gì, rồi ghi kết quả. Nó không tự hiểu yêu cầu và cũng không tự chọn pattern.
