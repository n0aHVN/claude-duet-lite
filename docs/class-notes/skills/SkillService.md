# SkillService

[Về mục lục](../README.md)

[SkillService.java](../../../backend/src/main/java/com/claudeduet/skills/SkillService.java) · `@Service`

## 1. Purpose (Mục đích)

- Tồn tại để: mở một phiên dùng Skill cho một run.
- Giải quyết: `SkillSession` có trạng thái riêng cho mỗi run nên không thể là bean của Spring.

## 2. Responsibilities (Trách nhiệm)

1. Giữ các thành phần chung và tạo `SkillSession` với chúng.
2. Cho agent toàn bộ chữ của Skill hợp với câu hỏi, hoặc không có gì.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `start()` | Tạo phiên cho một `runId` |
| `procedureFor()` | Nhờ model chọn Skill, nạp nó cùng các file phụ; rỗng nếu không có Skill hợp hoặc bước chọn bị lỗi |

### Example (Ví dụ)

```java
SkillSession session = skillService.start(runId, recorder.forRun(runId));
Skill skill = session.selectForWorkflow("daily-brief", "morning-brief");
String procedure = session.load().content();
```

```text
procedureFor(runId, "Why was the Alpha review moved?", …) → "# Meeting investigation …"
procedureFor(runId, "What is the order number in the email from the shop?", …) → rỗng
```

## 4. Dependencies (Phụ thuộc)

- Uses: `SkillLibrary`, `SkillSelector`, `SpanRepository`.
- Called by: `BriefWorkflow` (gọi `start()`), `AgentLoop` (gọi `procedureFor()`).
- Collaborates with: `SkillSession`, `ModelCallListener`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: một run bắt đầu cần Skill.
- Nhận dữ liệu từ: mã run và listener.
- Trả dữ liệu cho: runtime của run.

## 6. Important Notes

- Business rules: chọn Skill bị lỗi thì run vẫn đi tiếp, vì câu hỏi vẫn trả lời được khi không có Skill.
- Design patterns: Factory.
- Things to be careful about: gọi `start()` đã ghi ngay một span `DISCOVERED`, nên run phải tồn tại trong database trước.

## 7. My Understanding

Đây là quầy phát "thẻ mượn sách": mỗi run nhận một thẻ riêng.
