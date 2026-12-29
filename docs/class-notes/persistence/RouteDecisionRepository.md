# RouteDecisionRepository

[Về mục lục](../README.md)

[RouteDecisionRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/RouteDecisionRepository.java) · Spring Data `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: lưu và đọc `RouteDecision`.
- Giải quyết: truy cập database mà không viết SQL.

## 2. Responsibilities (Trách nhiệm)

1. Các thao tác có sẵn của `JpaRepository`; không có hàm riêng.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `save()`, `findById()` | Có sẵn từ `JpaRepository` |

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Data JPA, `RouteDecision`.
- Called by: `RunService`.
- Collaborates with: bảng `route_decision`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: kết thúc run.
- Nhận dữ liệu từ: `RunService`.
- Trả dữ liệu cho: `RunService`.

## 6. Important Notes

- Business rules: không có.
- Design patterns: Repository.
- Things to be careful about: phải lưu run trước, vì quyết định thuộc về run.

## 7. My Understanding

Cửa vào bảng biên bản quyết định, không có logic riêng.
