# Claude Duet Lite: trợ lý chuẩn bị ngày làm việc

Đề xuất Mock Project · L3+ AI Training Program, Batch 1

Repo: https://github.com/n0aHVN/claude-duet-lite

## 1. Ai dùng và đang đau ở đâu

**Người dùng:** một người đi làm sắp xếp công việc qua Gmail và Google Calendar.

Mỗi sáng, họ phải tự mở email và lịch rồi ghép lại trong đầu. Cách làm này hay sai ở ba chỗ:

- Sót email cần trả lời.
- Email báo họp nhưng quên đưa vào lịch.
- Giờ họp trong email và trên lịch khác nhau mà không nhận ra.

## 2. Giải pháp

| Input | AI làm gì | Output |
|---|---|---|
| Email gần đây, lịch sắp tới, tài liệu dự án | Xếp độ ưu tiên, tóm tắt, tìm cuộc họp và chỗ mâu thuẫn | Bản tóm tắt buổi sáng có nguồn; bản nháp trả lời và sự kiện lịch chờ duyệt |

**Ví dụ:** email viết "Mai họp Alpha lúc 10h". App soạn sẵn sự kiện 10:00, người dùng bấm Duyệt một lần, sự kiện có trên lịch.

**Chọn cách đơn giản nhất đủ dùng:** việc biết trước các bước thì chạy workflow; câu hỏi mở thì dùng một agent; chỉ khi việc tách được thành hai phần độc lập mới dùng hai agent phụ.

**An toàn:** AI chỉ đề xuất. Code kiểm tra dữ liệu, cấp quyền và giới hạn số bước. App không gửi, không xoá email.

## 3. Dữ liệu và tool

- **Dữ liệu:** email, sự kiện và tài liệu giả, trên tài khoản Google thử nghiệm.
- **Tool:** Gmail API, Google Calendar API, tìm kiếm tài liệu, qua một MCP server.
- **Nền tảng:** Next.js, Java Spring Boot, PostgreSQL, model qua OpenRouter; chạy local.

## 4. Chỗ dùng của bốn nhóm nội dung

Chi tiết từng module ở [Phụ lục A](#phụ-lục-a-kiến-thức-áp-dụng-vào-đâu).

| Nhóm | Dùng ở đâu |
|---|---|
| Prompt & Skill | Prompt có phiên bản, output theo JSON schema; skill tóm tắt buổi sáng và skill điều tra cuộc họp |
| Tool & MCP | Tool đọc email, lịch, tài liệu; tool tạo bản nháp và sự kiện phải được duyệt |
| Agent | Một agent trả lời câu hỏi mở như "Vì sao họp Alpha bị dời?"; hai agent phụ chỉ dùng khi việc tách được, và được so với cách đơn giản |
| Workflow & RAG | Tóm tắt buổi sáng là workflow cố định, có bước kiểm tra; RAG nhỏ trên tài liệu dự án, có trích nguồn |

## 5. Thước đo thành công

- Ít nhất 90% output đúng schema, trên ít nhất 20 ca kiểm thử, trong đó ít nhất 10% là câu không có đáp án, để kiểm tra app biết nói "không tìm thấy".
- 100% thông tin về email và cuộc họp trong bản tóm tắt có nguồn hợp lệ.
- 0 lần ghi vào Gmail hoặc Calendar khi chưa được duyệt.

## 6. Tiến độ

Đã xong đăng nhập Google và mã hoá token. Các tính năng AI bắt đầu từ 25/12, hoàn thành ngày 12/01, demo ngày 15/01. Kế hoạch ở [Phụ lục B](#phụ-lục-b-kế-hoạch-tổng-thể).

---

## Phụ lục A. Kiến thức áp dụng vào đâu

Các phần dưới đây là kế hoạch, trừ đăng nhập Google và mã hoá token đã xong.

### Ba yêu cầu, ba cách chạy

| Người dùng yêu cầu | Cách chạy | Vì sao |
|---|---|---|
| "Tóm tắt buổi sáng cho tôi" | Workflow | Các bước đã biết trước: đọc email và lịch, tóm tắt, kiểm tra nguồn |
| "Vì sao họp Alpha bị dời?" | Một agent | Bước sau phụ thuộc điều vừa tìm thấy: xem lịch, tìm email liên quan, rồi tra tài liệu |
| "Phân tích riêng email và lịch, rồi đối chiếu" | Hai agent phụ và một điều phối viên | Hai phần độc lập, làm song song được |

AI đề xuất cách chạy, code quyết định. Yêu cầu không rõ thì app hỏi lại.

### Theo từng module

| Module | Áp dụng vào đâu trong app | Bằng chứng khi demo |
|---|---|---|
| **G1 Prompting** | Mọi lời gọi AI: chỉ dẫn, bối cảnh và email nằm trong các thẻ XML riêng; output theo JSON schema; thiếu dữ liệu thì trả "không rõ". Ví dụ mẫu giúp xếp độ ưu tiên email | 5 output mẫu và log kiểm tra; bảng so sánh có và không có ví dụ mẫu |
| **G2 Skill** | Hai skill: `morning-brief` cho tóm tắt buổi sáng, `meeting-investigation` cho điều tra cuộc họp | App chọn đúng skill trên ít nhất 20 câu thử |
| **G3 Tool & MCP** | MCP server có tool đọc email, lịch và tài liệu; tool tạo bản nháp và sự kiện phải được duyệt | Một lần gọi đúng, một lần bị từ chối |
| **G4 Agent** | Điều tra cuộc họp: có giới hạn số bước, thời gian và chi phí; lưu từng bước để chạy tiếp; nhớ người gửi quan trọng | Tắt app giữa chừng, chạy lại, không tạo hai bản nháp |
| **G5 Multi-agent** | Một agent phụ đọc email, một agent phụ đọc lịch, mỗi bên chỉ có tool của mình | Bảng chất lượng và token so với cách đơn giản |
| **G6 Orchestrator** | Chia việc cho hai agent phụ, đối chiếu khi email và lịch ghi khác giờ; chấm bản tóm tắt và sửa tối đa một lần | Một nguồn lỗi vẫn có kết quả `PARTIAL`, nêu tên nguồn lỗi |
| **G7 Workflow** | Tóm tắt buổi sáng, gồm bước tìm email báo họp và soạn sự kiện; công tắc tắt AI, quay về prompt cũ | Email báo họp 10h thành sự kiện sau một lần duyệt; báo cáo chi phí |
| **G8 Harness** | Lớp Java bao quanh mọi cách chạy: kiểm tra quyền, giới hạn, thử lại, ghi vết | Trace có lý do dừng, token và chi phí |
| **G9 RAG** | Hỏi đáp trên vài tài liệu dự án giả. Email và lịch đọc trực tiếp qua API nên không cần RAG | Câu trả lời có nguồn, hai bản tài liệu mâu thuẫn, một câu "không tìm thấy" |

### Kiểm soát rủi ro

| Rủi ro | Cách chặn |
|---|---|
| AI bịa thông tin | Code loại thông tin không có nguồn hợp lệ |
| Email chứa lệnh độc | Coi email là dữ liệu; quyền nằm trong code, không nằm trong prompt |
| AI chạy mãi hoặc tốn tiền | Giới hạn số bước, thời gian, chi phí; dừng khi lặp lại cùng một lời gọi |
| Ghi nhầm lên Gmail hoặc Calendar | Người dùng duyệt đúng nội dung đó; khoá chống tạo trùng |

---

## Phụ lục B. Kế hoạch tổng thể

| Giai đoạn | Ngày | Làm gì | Kết quả |
|---|---|---|---|
| Chuẩn bị | 23/12 | Dựng project, đăng nhập Google, mã hoá token | **Đã xong** |
| 1. Prompt & Skill | 24/12–27/12 | Đề bài, prompt v1, skill đầu tiên, bộ chọn cách chạy, bộ đánh giá | 5 output đúng schema; ít nhất 20 ca kiểm thử |
| 2. Tool, agent và tóm tắt buổi sáng | 28/12–01/01 | Đọc Gmail và Calendar, MCP server, harness, phân quyền, trích nguồn, skill thứ hai | Bản tóm tắt buổi sáng đầu tiên có nguồn |
| 3. Duyệt, bộ nhớ và multi-agent | 02/01–06/01 | Lưu và chạy tiếp, duyệt bản nháp, email thành sự kiện, hai agent phụ, bộ chấm | Luồng email → duyệt → lịch chạy trọn vẹn |
| 4. RAG và vận hành | 07/01–10/01 | Hỏi đáp tài liệu, giao diện, tắt AI, báo cáo chi phí, cố ý gây lỗi để thử | Demo được trên giao diện; bảng kết quả đo |
| 5. Hoàn thiện | 11/01–12/01 | Tải tài liệu lên (tuỳ chọn), chấm tay 30–50 bản tóm tắt, đánh giá cuối | Bảng đánh giá, kịch bản demo và video |
| Dự phòng | 13/01–14/01 | Sửa lỗi, tập demo | |
| **Demo** | **15/01** | Demo trực tiếp và phỏng vấn 1:1 | |

**Khối lượng:** ước lượng khoảng 70 giờ, tức khoảng 3,5 giờ mỗi ngày.

**Nếu trễ, bỏ theo thứ tự:** tải tài liệu lên, lịch tự chạy lúc 08:00, tạo sự kiện từ email. Không bỏ các phần an toàn và đánh giá.

**Ngoài phạm vi:** gửi hoặc xoá email, sửa hoặc xoá sự kiện, mời người khác, vector database, triển khai lên máy chủ thật.
