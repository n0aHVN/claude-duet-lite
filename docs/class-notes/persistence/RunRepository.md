# RunRepository

[Về mục lục](../README.md)

[RunRepository.java](../../../backend/src/main/java/com/claudeduet/persistence/RunRepository.java) · Spring Data `interface`

## 1. Purpose (Mục đích)

- Tồn tại để: đọc, ghi `Run` và cộng chi phí của các lần gọi model.
- Giải quyết: cộng dồn an toàn khi nhiều lần gọi chạy song song.

## 2. Responsibilities (Trách nhiệm)

1. Tìm run theo mã và chủ của nó.
2. Cộng token và chi phí bằng một câu SQL.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `findByIdAndUserId()` | Chỉ trả run của đúng người dùng |
| `findTop50By…RequestIsNotNull…` | Chỉ tin nhắn của người dùng, không có tin nhắn của app |
| `findTop50By…ReadAtIsNull…()` / `markRead()` | Tin nhắn của app chưa hiện; đánh dấu đã hiện |
| `lockOpen()` | Giữ một run chưa kết thúc đến hết transaction |
| `addModelCall()` | Cộng token và chi phí của một lần gọi |

### Example (Ví dụ)

Ba lần gọi model của cùng một run:

| Lệnh | `tokens` | `cost` |
|---|---:|---:|
| Trước lần đầu | `null` | `null` |
| `addModelCall(run, 1381, 0.000049)` | 1381 | 0.000049 |
| `addModelCall(run, 873, 0.000030)` | 2254 | 0.000079 |
| `addModelCall(run, 1019, null)` | 3273 | `null`, vì có một lần không rõ giá |

## 4. Dependencies (Phụ thuộc)

- Uses: Spring Data JPA, SQL của PostgreSQL.
- Called by: `RunService`, `ModelCallRecorder`, `ConversationService`, `AppMessages`, `MessageController`.
- Collaborates with: bảng `run`.

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tạo run, sau mỗi lần gọi model, và khi kết thúc.
- Nhận dữ liệu từ: các service.
- Trả dữ liệu cho: các service.

## 6. Important Notes

- Business rules: một lần gọi không rõ chi phí thì tổng chi phí thành `null` và giữ nguyên `null`. Không biết thì không giả vờ là 0.
- Design patterns: Repository; cập nhật nguyên tử (atomic update).
- Things to be careful about: luôn dùng `findByIdAndUserId`, không dùng `findById`, với mã đến từ người dùng. `addModelCall` cần có transaction, và nó xóa persistence context.

## 7. My Understanding

Hai hàm riêng của nó giải quyết hai rủi ro: đọc run của người khác, và mất số khi cộng song song.
