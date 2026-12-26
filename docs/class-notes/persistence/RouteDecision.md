# RouteDecision

[Về mục lục](../README.md)

[RouteDecision.java](../../../backend/src/main/java/com/claudeduet/persistence/RouteDecision.java) · `@Entity`, bảng `route_decision`

## 1. Purpose (Mục đích)

- Tồn tại để: lưu pattern mà một run nhận được và lý do.
- Giải quyết: so sánh được đề xuất của model với lựa chọn của code.

## 2. Responsibilities (Trách nhiệm)

1. Giữ pattern được đề xuất và pattern được chọn.
2. Giữ workflow, confidence và lý do.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `getRecommendedPattern()` | Model đề xuất; có thể `null` |
| `getSelectedPattern()` | Code đã chọn |
| `getReason()` | Lý do do code viết |

### Example (Ví dụ)

| run_id | recommended_pattern | selected_pattern | workflow | confidence | reason |
|---|---|---|---|---:|---|
| `6f1c…` | `DIRECT_TOOL` | `CLARIFY` | `null` | 0.5 | Confidence 0.5 is below 0.7 |

Dòng này cho thấy model đề xuất một cách, còn code chọn cách khác.

## 4. Dependencies (Phụ thuộc)

- Uses: JPA, `RoutePattern`.
- Called by: `RunService` tạo, `RunController` đọc.
- Collaborates with: `PolicyEngine.Route` (nguồn của dữ liệu), `Run`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: kết thúc run, cùng transaction với `Run`.
- Nhận dữ liệu từ: `PolicyEngine`, qua `RunService`.
- Trả dữ liệu cho: `RunController`, để hiện đường đi và lý do trong chat.

## 6. Important Notes

- Business rules: constitution (nguyên tắc II) yêu cầu lưu đề xuất, lựa chọn và lý do cho mỗi run.
- Design patterns: Entity bất biến (mọi cột `updatable = false`).
- Things to be careful about: khi model lỗi trước lúc chọn thì không có dòng nào cho run đó. Khóa chính là mã run, nên mỗi run có tối đa một dòng.

## 7. My Understanding

Đây là biên bản của quyết định: model nói gì, code chọn gì, vì sao. Viết một lần và không sửa.
