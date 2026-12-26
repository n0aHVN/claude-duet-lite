# WorkflowRegistry

[Về mục lục](../README.md)

[WorkflowRegistry.java](../../../backend/src/main/java/com/claudeduet/routing/WorkflowRegistry.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: giữ danh sách các công việc đã biết và lặp lại.
- Giải quyết: chỉ những workflow do lập trình viên khai báo mới được chọn.

## 2. Responsibilities (Trách nhiệm)

1. Khai báo workflow `daily-brief`: mô tả, khả năng cần dùng và Skill `morning-brief`.
2. Tìm workflow theo tên.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `all()` | Mọi workflow, dùng để điền prompt |
| `find()` | Tìm theo tên, trả `Optional` |

### Example (Ví dụ)

```text
find("daily-brief") → Workflow[name=daily-brief, capabilities=[GMAIL, CALENDAR], skill=morning-brief, …]
find("send-mail")   → Optional.empty
```

## 4. Dependencies (Phụ thuộc)

- Uses: `Capability`.
- Called by: `RequestAnalyzer`, `PolicyEngine`, `EvaluationTask`.
- Collaborates with: `SkillLibrary`, qua tên Skill (chưa nối trong code).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tạo prompt, kiểm tra câu trả lời, và chọn pattern.
- Nhận dữ liệu từ: danh sách viết sẵn trong constructor.
- Trả dữ liệu cho: `RequestAnalyzer` và `PolicyEngine`.

## 6. Important Notes

- Business rules: yêu cầu hoặc câu trả lời của model không thể thêm workflow.
- Design patterns: Registry.
- Things to be careful about: đăng ký ở đây chưa có nghĩa là chạy được; phần thực thi workflow chưa được viết. Constructor nhận danh sách là dành cho test.

## 7. My Understanding

Đây là "thực đơn" các việc quen thuộc của app. Model chỉ được chọn món có trong thực đơn, và chỉ code mới thêm được món.
