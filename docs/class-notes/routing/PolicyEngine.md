# PolicyEngine

[Về mục lục](../README.md)

[PolicyEngine.java](../../../backend/src/main/java/com/claudeduet/routing/PolicyEngine.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: chọn pattern xử lý bằng luật cố định, không dùng model.
- Giải quyết: model có thể sai hoặc bị thao túng, nên code phải là bên quyết định.

## 2. Responsibilities (Trách nhiệm)

1. Từ chối yêu cầu mà app không bao giờ làm.
2. Hỏi lại khi yêu cầu chưa rõ, gồm nhiều yêu cầu, hoặc confidence dưới 0.7.
3. Chọn pattern đơn giản nhất phù hợp.
4. Ghi lý do do code viết.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `select()` | Chạy các luật theo thứ tự và trả `Route` |
| `doubt()` | Tìm lý do phải hỏi lại, nếu có |
| `question()` | Chọn câu hỏi: của model, hoặc câu có sẵn |
| `hasWorker()` | Kiểm tra subtask có worker thật không |
| `isSingleRead()` | Kiểm tra chỉ cần đọc một nguồn một lần |

### Example (Ví dụ)

Cùng là đề xuất `DIRECT_TOOL` của model, nhưng code chọn khác nhau tùy mô tả:

| Mô tả của model | `selected` | `reason` |
|---|---|---|
| 1 nguồn, confidence 0.95 | `DIRECT_TOOL` | One read of one source is enough |
| 1 nguồn, confidence 0.5 | `CLARIFY` | Confidence 0.5 is below 0.7 |
| `NOT_SUPPORTED` | `DENY` | The app never does what is asked for |
| `known_workflow` là `daily-brief` | `WORKFLOW` | The registered workflow daily-brief does this |
| 2 nguồn, không có subtask độc lập | `SINGLE_AGENT` | No workflow does this and one read is not enough |
| `requires_dynamic_execution` là `true` | `SINGLE_AGENT` | The next step depends on what is found |

## 4. Dependencies (Phụ thuộc)

- Uses: `WorkflowRegistry`, `RequestAnalysis`, `RoutePattern`, `Capability`.
- Called by: `RunService`; `EvaluationTask.RouteTask`.
- Collaborates with: `RouteDecision` (nơi lưu kết quả).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: đã có mô tả của model, hoặc biết là model không mô tả được.
- Nhận dữ liệu từ: `RunService` (`analysis` và `Resources`).
- Trả dữ liệu cho: `RunService`, dạng `Route`.

## 6. Important Notes

- Business rules, theo thứ tự:
  1. Không có mô tả hợp lệ → `CLARIFY`
  2. `NOT_SUPPORTED` → `DENY`
  3. Có nghi ngờ → `CLARIFY`
  4. Có workflow đã đăng ký → `WORKFLOW`
  5. Từ 2 subtask độc lập, đủ worker và ngân sách → `MULTI_AGENT`
  6. Một lần đọc một nguồn → `DIRECT_TOOL`
  7. Còn lại → `SINGLE_AGENT`
- Design patterns: rule engine đơn giản; hàm `select` không có tác dụng phụ nên dễ test.
- Things to be careful about: thứ tự luật là một phần của an toàn. Phép so sánh viết `!(confidence >= 0.7)` để `NaN` cũng bị coi là nghi ngờ. `Resources` do code điền, không lấy từ yêu cầu hay model; hiện luôn là `NO_WORKERS`.

## 7. My Understanding

Đây là nơi thể hiện rõ nhất nguyên tắc "LLM proposes, backend decides". Nó xét các luật theo thứ tự từ an toàn đến đơn giản, và chỉ ghi lại đề xuất của model chứ không làm theo.
