# Run

[Về mục lục](../README.md)

[Run.java](../../../backend/src/main/java/com/claudeduet/persistence/Run.java) · `@Entity`, bảng `run`

## 1. Purpose (Mục đích)

- Tồn tại để: lưu một yêu cầu và kết quả của nó.
- Giải quyết: mọi yêu cầu đều truy lại được: ai hỏi, hỏi gì, kết thúc ra sao, tốn bao nhiêu.

## 2. Responsibilities (Trách nhiệm)

1. Giữ yêu cầu, người dùng, hội thoại và run trước.
2. Giữ trạng thái cuối, lý do dừng và câu trả lời.
3. Giữ tổng token, chi phí và thời gian.
4. Không cho kết thúc hai lần, trừ khi người dùng quyết định về một thẻ duyệt.

## 3. Key Methods (Các phương thức quan trọng)

| Method | Chức năng |
|---|---|
| `end()` | Kết thúc run; lỗi nếu đã kết thúc |
| `decided()` | Ghi kết quả của một thẻ duyệt; chỉ được từ `WAITING_APPROVAL` |
| `decidedBelow()` | Như trên, nhưng giữ câu trả lời (bản tin hằng ngày) và ghi kết quả ở bên dưới |
| `getStatus()` | Trạng thái cuối; `null` khi đang chạy |
| `getStopReason()` | Mã lý do, ví dụ `CLARIFICATION_ASKED` |
| `getConversationId()` | Hội thoại chứa tin nhắn này |
| `ofWatch()` | Run do app tự bắt đầu: không có yêu cầu, có khóa `schedule_key` |
| `intoConversation()` | Biến run của app thành tin nhắn trong hội thoại; chỉ một lần |
| `isUnread()` / `getSentAt()` | Tin nhắn của app chưa được trang nào hiện; thời điểm hiện trong chat |
| `getPreviousRunId()` | Tin nhắn ngay trước đó đã có câu trả lời |

### Example (Ví dụ)

| Cột | Khi vừa tạo | Sau `end(COMPLETED, "ANSWERED", …)` |
|---|---|---|
| `request` | What is my latest email | không đổi |
| `status` | `null` | `COMPLETED` |
| `stop_reason` | `null` | `ANSWERED` |
| `reply` | `null` | Your latest email is from Lan … |
| `finished_at` | `null` | 2026-12-25 08:30:05 |

Gọi `end()` lần thứ hai thì lỗi `The run has already ended`.

## 4. Dependencies (Phụ thuộc)

- Uses: JPA.
- Called by: `ConversationService` và `AppMessages` (tạo), `RunService` (kết thúc), `RunController` và `ConversationController` (đọc).
- Collaborates with: `Conversation`, `Evidence`, `RunRepository`, `RouteDecision`, `Span` (cùng mã run).

## 5. Position in Workflow (Vị trí trong luồng xử lý)

- Được gọi khi: tạo ở đầu luồng, kết thúc ở cuối luồng.
- Nhận dữ liệu từ: `RunService`.
- Trả dữ liệu cho: `RunController`, rồi người dùng.

## 6. Important Notes

- Business rules: năm trạng thái cuối theo constitution: `COMPLETED`, `PARTIAL`, `WAITING_APPROVAL`, `FAILED`, `LIMIT_REACHED`.
- Design patterns: Entity bảo vệ trạng thái của chính nó.
- Things to be careful about: `tokens` và `cost` chỉ đọc trong entity; chỉ `RunRepository.addModelCall` ghi chúng. Yêu cầu và câu trả lời được lưu dạng chữ, nên bảng này có dữ liệu riêng tư.

## 7. My Understanding

Một run là một dòng trong sổ: câu hỏi vào, kết quả ra. Trạng thái chỉ được ghi một lần (và một lần nữa khi thẻ duyệt có kết quả), nên lịch sử không bị sửa.
