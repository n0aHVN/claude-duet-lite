# Skill

[Về mục lục](../README.md)

[Skill.java](../../../backend/src/main/java/com/claudeduet/skills/Skill.java) · `record`

## 1. Purpose (Mục đích)

- Tồn tại để: chứa phần tóm tắt của một Skill mà không có nội dung.
- Giải quyết: chọn Skill không cần nạp toàn bộ chữ, nên prompt ngắn hơn.

## 2. Responsibilities (Trách nhiệm)

1. Giữ tên, mô tả, phiên bản, người phụ trách, phạm vi và tool cần dùng.
2. Định nghĩa `Text` cho nội dung đã nạp.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `name()`, `description()`, `version()` | Thông tin tóm tắt |
| `owner()`, `scope()` | Ai phụ trách Skill và Skill dùng cho việc gì; model không thấy hai ô này |
| `requiredTools()` | Tool mà Skill cần, chỉ để thông tin |
| `Text.lines()` | Số dòng của nội dung |

### Example (Ví dụ)

```text
Skill(name          = "morning-brief",
      description   = "Prepares an overview of the user's own day …",
      version       = "2",
      owner         = "Project owner of Claude Duet Lite",
      scope         = "The user's own day …",
      requiredTools = [gmail_search_messages, gmail_get_message, calendar_list_events])
```

## 4. Dependencies (Phụ thuộc)

- Uses: không có.
- Called by: `SkillLibrary` tạo; `SkillSelector`, `SkillSession` đọc.
- Collaborates with: không có.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: từ lúc khởi động đến khi nạp Skill.
- Nhận dữ liệu từ: header của `SKILL.md`.
- Trả dữ liệu cho: `SkillSelector`, `SkillSession`.

## 6. Important Notes

- Business rules: `requiredTools` không cấp quyền; quyền được kiểm tra riêng cho mỗi lần gọi tool.
- Design patterns: đối tượng giá trị bất biến.
- Things to be careful about: đừng dùng `requiredTools` làm danh sách tool được phép.

## 7. My Understanding

Đây là tấm thẻ mục lục của một cuốn hướng dẫn. Nó nói cuốn sách về cái gì, nhưng không chứa cuốn sách và không cho phép điều gì.
