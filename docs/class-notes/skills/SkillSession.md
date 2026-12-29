# SkillSession

[Về mục lục](../README.md)

[SkillSession.java](../../../backend/src/main/java/com/claudeduet/skills/SkillSession.java) · class có trạng thái, mỗi run một đối tượng

## 1. Purpose (Mục đích)

- Tồn tại để: dẫn một run qua các bước cố định: tìm thấy, chọn, nạp, đọc file phụ.
- Giải quyết: đảm bảo đúng thứ tự và mọi bước đều có ghi vết.

## 2. Responsibilities (Trách nhiệm)

1. Ghi các Skill tìm thấy.
2. Chọn một lần, theo workflow hoặc theo model.
3. Nạp nội dung và đọc file phụ.
4. Ghi span cho mỗi bước, không kèm nội dung.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `selectForWorkflow()` | Chọn Skill mà workflow chỉ định, không gọi model |
| `selectForRequest()` | Nhờ model chọn, có thể không chọn Skill nào |
| `load()` | Trả nội dung của Skill đã chọn |
| `linkedFiles()` | Tên các file phụ của Skill đã nạp |
| `read()` | Trả file phụ, hoặc rỗng và ghi `REFUSED` |

### Example (Ví dụ)

Các span được ghi khi dùng `morning-brief`:

| name | outcome | sanitized_args |
|---|---|---|
| `catalog` | `DISCOVERED` | `{ "skills": [ { "name": "meeting-investigation", "version": "2" }, { "name": "morning-brief", "version": "2" } ] }` |
| `morning-brief` | `SELECTED` | `{ "selected_by": "WORKFLOW", "workflow": "daily-brief" }` |
| `morning-brief` | `LOADED` | `{ "version": "2", "lines": 46, "characters": 2553 }` |
| `morning-brief` | `RESOURCE_READ` | `{ "file": "references/priority-rubric.md", "lines": 21, "characters": 1227 }` |

Đọc một file không thuộc Skill thì ghi `REFUSED` / `UNKNOWN_FILE`.

## 4. Dependencies (Phụ thuộc)

- Uses: `SkillLibrary`, `SkillSelector`, `SpanRepository`, `Span`.
- Called by: `SkillService` tạo ra và dùng cho agent; `BriefWorkflow` gọi các bước cho báo cáo.
- Collaborates with: `InvalidSkillChoiceException`, `ModelCallListener`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước bước đầu tiên của agent, hoặc khi báo cáo cần quy tắc xếp hạng và dạng bài viết.
- Nhận dữ liệu từ: tên workflow, hoặc yêu cầu của người dùng.
- Trả dữ liệu cho: runtime, dạng chữ để đưa vào prompt.

## 6. Important Notes

- Business rules: mỗi run chỉ chọn một lần; phải chọn rồi mới nạp, nạp rồi mới đọc file phụ. Skill không bao giờ thay đổi quyền.
- Design patterns: state machine đơn giản.
- Things to be careful about: gọi sai thứ tự thì ném `IllegalStateException`. Tên file bị từ chối không được ghi lại, vì có thể là chữ do model viết. Không an toàn khi nhiều thread dùng chung.

## 7. My Understanding

Nó giống phiếu mượn sách có đóng dấu từng bước. Không thể đọc sách chưa mượn, và người kiểm tra sau này biết run đã dùng cuốn nào.
