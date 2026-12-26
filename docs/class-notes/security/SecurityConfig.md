# SecurityConfig

[Về mục lục](../README.md)

[SecurityConfig.java](../../../backend/src/main/java/com/claudeduet/security/SecurityConfig.java) · `@Configuration`

## 1. Purpose (Mục đích)

- Tồn tại để: quy định ai được gọi địa chỉ nào và cấu hình đăng nhập Google.
- Giải quyết: phân quyền nằm ở một chỗ, không rải trong từng controller.

## 2. Responsibilities (Trách nhiệm)

1. Mở `/actuator/health` và `GET /api/connection`; bắt đăng nhập với phần còn lại của `/api/**`; chặn mọi địa chỉ khác.
2. Nối đăng nhập OAuth2 với `GoogleSignInHandler` và `RequestAuthorizedClients`.
3. Xin quyền offline, và chỉ hỏi lại sự đồng ý khi cần.
4. Trả lỗi 401 và 403 dạng JSON ngắn.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `securityFilterChain()` | Bean chứa toàn bộ luật truy cập |
| `mcpFilterChain()` | Luật riêng cho `/mcp`: chỉ nhận request có `McpSecret` |
| `authorizationRequestResolver()` | Thêm `access_type=offline` và, nếu cần, `prompt=consent` |
| `notSignedIn()` | Trả 401 `NOT_SIGNED_IN` |
| `reply()` | Ghi mã lỗi JSON |

### Example (Ví dụ)

| Request | Kết quả |
|---|---|
| `GET /actuator/health`, chưa đăng nhập | 200 |
| `GET /api/connection`, chưa đăng nhập | 200 `{ "signedIn": false }` |
| `POST /api/runs`, chưa đăng nhập | 401 `{ "code": "NOT_SIGNED_IN" }` |
| `POST /api/runs`, đã đăng nhập, thiếu CSRF token | 403 `{ "code": "FORBIDDEN" }` |
| `POST /mcp`, không có `McpSecret` | 401 `{ "code": "NOT_SIGNED_IN" }` |

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Security, `GoogleSignInHandler`, `GoogleConnectionService`, `RequestAuthorizedClients`, `SessionUser`, `McpSecret`.
- Called by: Spring khi khởi động; filter chain chạy với mọi request.
- Collaborates with: mọi controller trong `api`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: trước khi request tới controller.
- Nhận dữ liệu từ: HTTP request và session.
- Trả dữ liệu cho: controller nếu được phép, hoặc trả lỗi ngay.

## 6. Important Notes

- Business rules: mặc định là từ chối (`denyAll`).
- Design patterns: Filter chain (Chain of Responsibility) của Spring Security; Builder.
- Things to be careful about: không tắt CSRF, vì các cổng localhost dùng chung cookie. Endpoint mới ngoài `/api` sẽ bị chặn cho đến khi được thêm vào đây.

## 7. My Understanding

Đây là người bảo vệ ở cổng. Mọi thứ đều đóng, chỉ những cửa được ghi rõ mới mở.
