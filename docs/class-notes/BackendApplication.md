# BackendApplication

[Về mục lục](README.md)

[BackendApplication.java](../../backend/src/main/java/com/claudeduet/BackendApplication.java) · class khởi động

## 1. Purpose (Mục đích)

- Tồn tại để: khởi động ứng dụng Spring Boot.
- Giải quyết: cho Spring biết phải quét package nào để tìm các component.

## 2. Responsibilities (Trách nhiệm)

1. Chứa hàm `main`.
2. Bật cấu hình tự động và quét component từ `com.claudeduet` trở xuống.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `main()` | Gọi `SpringApplication.run` |

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Boot.
- Called by: JVM, hoặc `mvnw spring-boot:run`.
- Collaborates with: mọi `@Component`, `@Service`, `@Configuration` trong dự án.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: ứng dụng khởi động, một lần.
- Nhận dữ liệu từ: tham số dòng lệnh và `application.properties`.
- Trả dữ liệu cho: không trả gì; nó tạo ra application context.

## 6. Important Notes

- Business rules: không có.
- Design patterns: không có; đây là điểm vào chuẩn của Spring Boot.
- Things to be careful about: phải nằm ở package gốc. Nếu chuyển vào package con, Spring sẽ không thấy các package còn lại.

## 7. My Understanding

Đây là nút bật của backend. Nó không có logic nào, chỉ bảo Spring tìm và ghép các class lại với nhau.
