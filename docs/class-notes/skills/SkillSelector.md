# SkillSelector

[Về mục lục](../README.md)

[SkillSelector.java](../../../backend/src/main/java/com/claudeduet/skills/SkillSelector.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: cho model chọn Skill theo tên và mô tả.
- Giải quyết: tìm Skill phù hợp với một câu yêu cầu tự do.

## 2. Responsibilities (Trách nhiệm)

1. Điền prompt `skill-selection` với danh sách Skill và yêu cầu.
2. Gọi model qua `CheckedCall`.
3. Chỉ nhận tên có thật hoặc `none`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `select()` | Trả `Outcome<Choice>`; lần gọi model được tính vào giới hạn của run |
| `check()` | Tên phải tồn tại hoặc là `none` |
| `template()` | Prompt đang dùng |

### Example (Ví dụ)

| Yêu cầu | Model trả về |
|---|---|
| "What needs my attention today?" | `{ "skill": "morning-brief" }` |
| "Why was the Project Alpha meeting moved?" | `{ "skill": "meeting-investigation" }` |
| "What is my latest email?" | `{ "skill": "none" }` |
| Tên không có trong danh sách | Bị từ chối: `skill must be the name of a listed skill or none` |

## 4. Dependencies (Phụ thuộc)

- Uses: `ModelClient`, `CheckedCall`, `PromptTemplate`, `OutputValidator`, `SkillLibrary`.
- Called by: `SkillSession.selectForRequest()`, `SkillTriggers`.
- Collaborates with: `ModelCallListener`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: cần Skill mà không có workflow nào chỉ định sẵn.
- Nhận dữ liệu từ: yêu cầu của người dùng.
- Trả dữ liệu cho: `SkillSession`.

## 6. Important Notes

- Business rules: `none` là câu trả lời hợp lệ.
- Design patterns: cùng cấu trúc với `RequestAnalyzer`.
- Things to be careful about: chất lượng chọn phụ thuộc vào câu mô tả trong Skill; `SkillTriggers` đo điều này. Nếu cả hai câu trả lời sai thì `value()` là `null`.

## 7. My Understanding

Model đọc mục lục và chỉ vào một cuốn sách, hoặc nói "không cần cuốn nào". Code kiểm tra cuốn đó có thật.
