# SkillLibrary

[Về mục lục](../README.md)

[SkillLibrary.java](../../../backend/src/main/java/com/claudeduet/skills/SkillLibrary.java) · `@Component`

## 1. Purpose (Mục đích)

- Tồn tại để: tìm, kiểm tra và cung cấp các Skill đi kèm app.
- Giải quyết: lỗi trong file Skill là lỗi lập trình, nên phải lộ ra ngay khi khởi động.

## 2. Responsibilities (Trách nhiệm)

1. Quét `skills/<name>/**/*.md`.
2. Kiểm tra header, tên, mô tả, phiên bản, người phụ trách, phạm vi, tool, độ dài, các file được liên kết và file `CHANGELOG.md`.
3. Cho danh sách tóm tắt mà không kèm nội dung.
4. Đọc nội dung chính hoặc file phụ khi được hỏi.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `all()` | Tên, mô tả, phiên bản, tool của mọi Skill |
| `find()` | Tìm Skill theo tên |
| `mainText()` | Nội dung của `SKILL.md`, không có header |
| `file()` | Nội dung file phụ; rỗng nếu không thuộc Skill |
| `linkedFiles()` | Tên các file phụ mà `SKILL.md` có liên kết tới |
| `check()` | Mọi luật kiểm tra lúc khởi động |

### Example (Ví dụ)

```text
find("morning-brief") → Skill[name=morning-brief, version=2, …]
find("send-mail")     → Optional.empty
file(skill, "references/priority-rubric.md")   → nội dung file
file(skill, "../../application.properties")    → rỗng, vì file không thuộc Skill
```

Nếu `SKILL.md` ghi một tool không có, app dừng khi khởi động: `Skill morning-brief: unknown tool gmail_send`.

## 4. Dependencies (Phụ thuộc)

- Uses: `Skill`, SnakeYAML (`SafeConstructor`), bộ quét resource của Spring.
- Called by: `SkillSelector`, `SkillSession`, `SkillService`, `SkillTriggers`.
- Collaborates with: file trong `resources/skills`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: khởi động (kiểm tra), rồi khi chọn và nạp Skill.
- Nhận dữ liệu từ: classpath.
- Trả dữ liệu cho: `SkillSelector` (tóm tắt) và `SkillSession` (nội dung).

## 6. Important Notes

- Business rules: tên phải trùng tên thư mục; mô tả tối đa 1024 ký tự; dưới 500 dòng; chỉ dùng tool trong `KNOWN_TOOLS`.
- Design patterns: Registry; fail-fast; progressive disclosure (tóm tắt trước, nội dung sau).
- Things to be careful about: `CHANGELOG.md` là cho người đọc, nên `file()` không bao giờ đưa nó cho model. Một Skill sai làm cả app không khởi động. `file()` tra trong danh sách có sẵn, không ghép đường dẫn từ tên được yêu cầu, nên không bị path traversal.

## 7. My Understanding

Đây là thư viện sách hướng dẫn của app. Nó kiểm tra mọi cuốn khi mở cửa, cho xem mục lục thoải mái, và chỉ đưa cuốn sách khi có người chọn.
