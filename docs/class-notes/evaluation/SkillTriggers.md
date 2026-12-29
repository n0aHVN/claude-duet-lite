# SkillTriggers

[Về mục lục](../README.md)

[SkillTriggers.java](../../../backend/src/main/java/com/claudeduet/evaluation/SkillTriggers.java) · chương trình có `main`

## 1. Purpose (Mục đích)

- Tồn tại để: đo xem model có chọn đúng Skill không.
- Giải quyết: mô tả của Skill có thể quá rộng (chọn nhầm) hoặc quá hẹp (bỏ sót).

## 2. Responsibilities (Trách nhiệm)

1. Chạy các yêu cầu có nhãn qua `SkillSelector`, 4 cuộc gọi song song.
2. Tính precision và recall, chung và cho từng Skill, cùng bảng nhầm lẫn.
3. Ghi `report.log`.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `main()` | Điểm vào |
| `run()` | Chạy mọi case và ghi báo cáo |
| `choose()` | Hỏi một case |
| `score()` | Tính `Score` |

### Example (Ví dụ)

Một đoạn của `report.log`:

```text
right  morning-brief | What needs my attention today?
should select a Skill: 14 of 14 right
precision 1.00, recall 1.00, failed calls 0
meeting-investigation: precision 1.00, recall 1.00

expected -> chosen: requests
meeting-investigation -> meeting-investigation: 7
```

## 4. Dependencies (Phụ thuộc)

- Uses: `SkillSelector`, `SkillLibrary`, `OpenRouterClient`.
- Called by: người chạy, từ dòng lệnh.
- Collaborates with: thư mục `evaluation/skill-triggers`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: sửa mô tả của Skill hoặc đổi model, ngoài luồng của app.
- Nhận dữ liệu từ: `cases.json`.
- Trả dữ liệu cho: `report.log`.

## 6. Important Notes

- Business rules: cuộc gọi lỗi không được tính là một lựa chọn Skill, nên không làm giảm precision, nhưng có thể làm giảm recall.
- Design patterns: không có gì đặc biệt; chương trình chạy theo lô.
- Things to be careful about: không lưu câu trả lời như `SavedAnswers`, nên mỗi lần chạy đều gọi model lại từ đầu.

## 7. My Understanding

Nó trả lời hai câu hỏi: khi model chọn Skill thì có đúng không (precision), và khi cần Skill thì model có chọn không (recall).
