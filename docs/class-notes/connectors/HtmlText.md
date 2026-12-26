# HtmlText

[Về mục lục](../README.md)

[HtmlText.java](../../../backend/src/main/java/com/claudeduet/connectors/HtmlText.java) · `final class` tiện ích

## 1. Purpose (Mục đích)

- Tồn tại để: đổi HTML thành chữ thường.
- Giải quyết: email và mô tả sự kiện hay chứa HTML, còn bằng chứng chỉ cần chữ.

## 2. Responsibilities (Trách nhiệm)

1. Bỏ các thẻ và chú thích.
2. Bỏ cả nội dung của `style`, `script`, `title`.
3. Đổi ký hiệu như `&amp;` thành ký tự.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `read()` | HTML → chữ, đi qua chuỗi một lần |
| `startsTag()` | Phân biệt thẻ với dấu `<` thường |
| `end()` | Tìm chỗ kết thúc thẻ hoặc cả phần tử |

### Example (Ví dụ)

```text
Vào: <style>p{}</style><p>Hi&nbsp;Lan,</p><p>1 < 2 &amp; 3</p><!-- x -->
Ra:    Hi Lan,  1 < 2 & 3
```

Nội dung của `<style>` và ghi chú bị bỏ. Dấu `<` trong `1 < 2` không phải là thẻ nên được giữ.

## 4. Dependencies (Phụ thuộc)

- Uses: `HtmlUtils` của Spring.
- Called by: `MessageText`, `CalendarConnector`.
- Collaborates with: `EvidenceRecord.cut` (gộp khoảng trắng sau đó).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: email chỉ có bản HTML, hoặc đọc mô tả sự kiện.
- Nhận dữ liệu từ: nội dung của Google.
- Trả dữ liệu cho: connector.

## 6. Important Notes

- Business rules: `a < b` vẫn là chữ, như trong trình duyệt.
- Design patterns: hàm tĩnh, quét một lượt.
- Things to be careful about: kết quả vẫn không tin cậy, và không được dùng như bộ lọc chống XSS. Không dùng regex phức tạp, vì email có thể được viết để làm chậm chương trình.

## 7. My Understanding

Nó gỡ lớp vỏ HTML để lấy phần người đọc nhìn thấy. Chữ sạch thẻ không có nghĩa là chữ đáng tin.
