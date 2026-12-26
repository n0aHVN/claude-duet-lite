# OutputValidator

[Về mục lục](../README.md)

[OutputValidator.java](../../../backend/src/main/java/com/claudeduet/llm/OutputValidator.java) · class generic `OutputValidator<T>`

## 1. Purpose (Mục đích)

- Tồn tại để: kiểm tra câu trả lời của model qua ba bước: JSON, schema, luật nghiệp vụ.
- Giải quyết: không tin câu trả lời của model cho đến khi code kiểm tra xong.

## 2. Responsibilities (Trách nhiệm)

1. Đọc JSON.
2. Kiểm tra theo JSON Schema (draft 2020-12).
3. Đổi thành object và chạy luật nghiệp vụ.
4. Cho biết sai ở bước nào và lỗi gì.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `validate()` | Chạy ba bước, dừng ở bước sai đầu tiên |
| `Result.valid()` | Đúng khi `failedAt` là `null` |

### Example (Ví dụ)

Kiểm tra câu trả lời cho prompt `request-analysis`:

| Model trả về | `failedAt` | `errors` |
|---|---|---|
| `Sure! Here it is` | `JSON` | `The answer is not one valid JSON object` |
| `"required_capabilities": ["slack"]` | `SCHEMA` | `does not have a value in the enumeration ["gmail", "calendar"]` |
| `"confidence": 1.5` | `RULES` | `confidence must be from 0 to 1` |
| JSON đúng | `null` | không có, và `value` được điền |

## 4. Dependencies (Phụ thuộc)

- Uses: thư viện `json-schema-validator`, Jackson.
- Called by: `CheckedCall`; `RequestAnalyzer.check`, `EmailAnalyzer.check`, `EvidenceAnswerer.check`.
- Collaborates with: `PromptTemplate` (cung cấp schema), `EmailRules`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: ngay sau khi model trả lời, hoặc khi chấm lại câu trả lời đã lưu.
- Nhận dữ liệu từ: chuỗi thô của model.
- Trả dữ liệu cho: `CheckedCall`, dạng `Result<T>`.

## 6. Important Notes

- Business rules: `value` chỉ có khi cả ba bước đều đạt.
- Design patterns: pipeline kiểm tra dừng sớm; Result object.
- Things to be careful about: số quá lớn vẫn có thể đúng schema nhưng Java không đọc được; trường hợp này được tính là lỗi `SCHEMA`. Hợp lệ không có nghĩa là đúng sự thật.

## 7. My Understanding

Nó giống ba cửa kiểm tra nối tiếp: có phải JSON không, có đúng khuôn không, có hợp lý không. Rớt cửa nào thì dừng và báo cửa đó.
