# InvalidSkillChoiceException

[Về mục lục](../README.md)

[InvalidSkillChoiceException.java](../../../backend/src/main/java/com/claudeduet/skills/InvalidSkillChoiceException.java) · exception

## 1. Purpose (Mục đích)

- Tồn tại để: báo rằng model đã hai lần nêu một Skill không hợp lệ.
- Giải quyết: phân biệt "model chọn sai" với "model nói không cần Skill".

## 2. Responsibilities (Trách nhiệm)

1. Mang một thông báo cố định.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| Constructor | Đặt thông báo |

### Example (Ví dụ)

```text
Lần 1: { "skill": "email-brief" } → không có Skill này, model được sửa một lần
Lần 2: { "skill": "brief" }       → vẫn không có
→ InvalidSkillChoiceException: The model did not name an existing Skill
```

## 4. Dependencies (Phụ thuộc)

- Uses: `RuntimeException`.
- Called by: `SkillSession.selectForRequest()` ném ra.
- Collaborates with: runtime sau này sẽ bắt nó; hiện chưa có nơi nào bắt.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: câu trả lời đầu và câu sửa đều sai.
- Nhận dữ liệu từ: `SkillSelector` (`value()` là `null`).
- Trả dữ liệu cho: bên gọi `SkillSession`.

## 6. Important Notes

- Business rules: không tự đoán Skill thay model.
- Design patterns: exception theo nghiệp vụ.
- Things to be careful about: khi ném lỗi, phiên chưa được đánh dấu là đã chọn, nên về kỹ thuật vẫn chọn lại được.

## 7. My Understanding

Lỗi này nghĩa là "không biết model muốn Skill nào". App dừng thay vì chọn bừa.
