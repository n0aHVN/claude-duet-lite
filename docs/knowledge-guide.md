# Kiến thức cần nắm để đạt đủ 64/64 mục DoD

Tài liệu ôn tập và làm bài cho **L3+ AI Training Program, Batch 1**, áp dụng vào Claude Duet Lite.
Nguồn: trang AIM (lộ trình, DoD checklist) và 66 trang trong thư viện roadmap, đọc ngày 23/12/2026; file
*L2c → L3a Technical Roadmap v1.1* (33 checkpoint), đọc ngày 24/12/2026.
Nội dung được viết lại và rút gọn. Mọi ticket (CDL-7 đến CDL-40) nằm trong [backlog](backlog.md); trạng thái và ngày xem trên Jira.

**Hạn nộp**

| Hạn | Cần nộp |
|---|---|
| Thứ Năm 24/12 | Bản mô tả đề tài 1 trang trên Drive chung, repo có problem statement trong README, dán cả hai link vào AIM |
| Thứ Sáu 25/12, trước giờ học | Slide 3 phần: Khái niệm, Tip & trick, Repo/Usecase; mỗi phần tối đa 5 slide, nội dung bao trùm P01–P03 |
| Thứ Sáu 25/12, buổi online | Pitch 3 phút; trình bày một phần G1 trong 12 phút |
| Thứ Bảy 26/12, 22:00 | Prompt v1 áp dụng vào project, 5 output mẫu, log validator |
| Thứ Sáu 15/01 | Demo trực tiếp và phỏng vấn 1:1 |

**Mục lục:** [Cách tính điểm](#1-cách-tính-điểm) · [Nguyên tắc chung](#2-nguyên-tắc-chung-cho-mọi-module) ·
[Bản đồ kiến trúc](#3-bản-đồ-kiến-trúc) ·
[G1 Prompting](#g1-prompting-10-mục) · [G2 Skill](#g2-skill-6-mục) · [G3 Tool & MCP](#g3-tool-calling-và-mcp-7-mục) ·
[G4 Agent](#g4-agent-14-mục) · [G5 Multi-agent](#g5-multi-agent-6-mục) · [G6 Orchestrator](#g6-orchestrator-6-mục) ·
[G7 Workflow](#g7-workflow-4-mục) · [G8 Harness](#g8-harness-5-mục) · [G9 RAG](#g9-rag-6-mục) ·
[Artifact theo checkpoint](#artifact-theo-checkpoint) · [Mock Project](#mock-project-và-demo) · [Thứ tự làm](#thứ-tự-làm) ·
[Điểm cần hỏi mentor](#điểm-chưa-rõ-cần-hỏi-mentor)

---

## 1. Cách tính điểm

- DoD có **64 mục, tất cả đều bắt buộc**. Mỗi mục tự đánh giá là Đạt, Một phần hoặc Chưa đạt, kèm link bằng chứng.
- Module có **một mục Chưa đạt thì điểm tối đa là 69**. Vì vậy, bỏ sót một mục nhỏ thiệt hơn làm chưa thật đẹp một mục lớn.
- Mục chỉ được tính khi **cả bạn và mentor** xác nhận.
- Trang **không công bố** cách chia điểm từ 70 đến 100, cũng không nói "Một phần" bị trừ bao nhiêu. Đủ 64 mục là
  điều kiện cần. Tài liệu này không thể cam kết điểm 100.

| Module | Mục | Ngày thi | Module | Mục | Ngày thi |
|---|---:|---|---|---:|---|
| G1 Prompting | 10 | D1 | G6 Orchestrator | 6 | D12 |
| G2 Skill | 6 | D3 | G7 Workflow | 4 | D15 |
| G3 Tool & MCP | 7 | D5 | G8 Harness | 5 | D13 |
| G4 Agent | 14 | D8 | G9 RAG | 6 | D13 |
| G5 Multi-agent | 6 | D10 | | | |

**Một mục được coi là xong khi có đủ bốn thứ:**

1. Code hoặc tài liệu nằm trong repo.
2. Test hoặc log cho thấy nó chạy, gồm cả trường hợp lỗi.
3. Link mentor mở được, không chứa token hay dữ liệu thật.
4. Bạn tự giải thích được: nó là gì, vì sao chọn, giới hạn ở đâu.

## 2. Nguyên tắc chung cho mọi module

Phần này lặp lại ở mọi module và rất dễ bị hỏi khi phỏng vấn.

**Sáu nguyên tắc**

1. **Đơn giản trước.** Một lời gọi → workflow → agent → multi-agent. Chỉ lên bậc khi số đo cho thấy đáng.
2. **Model đề xuất, code quyết định.** Code kiểm tra, giới hạn, cấp quyền và quyết định lúc dừng.
3. **Viết đánh giá trước tính năng.** Mỗi lỗi thật trở thành một ca test.
4. **Lỗi thì dừng rõ ràng.** Trả trạng thái cụ thể, không đoán.
5. **Phòng thủ nhiều lớp.** Prompt, schema, quyền, hook, sandbox và người duyệt chặn những loại lỗi khác nhau.
6. **Báo cáo đủ bốn số:** chất lượng, chi phí, độ trễ, rủi ro.

**Gateway: mức mặc định để bắt đầu** (chỉnh lại theo số đo của mình)

| Kiểm soát | Mức mặc định | Bằng chứng |
|---|---|---|
| Vòng lặp | 20–50 lượt; cùng lời gọi 3 lần thì dừng; agent con sâu 1–2 tầng, tối đa 3–5 nhánh | Config và trace chạm từng giới hạn |
| Chống bịa | Mỗi khẳng định có nguồn; ≥10% ca không có đáp án; 100% tool call qua schema | Điểm bám nguồn, tỷ lệ từ chối |
| Thử lại | API 3 lần, tool 2, sửa output 1–2, lập lại kế hoạch 1; thêm tối đa 10–20% lời gọi | Bảng chính sách, test gây lỗi |
| Chi phí | Trần theo lần chạy và theo ngày | Chi phí mỗi tác vụ so với baseline |
| An toàn | Ghi, xoá, gửi: mặc định `ASK` hoặc `DENY` | Log duyệt, log từ chối, bảng ca injection |
| Theo dõi | 100% lần chạy có trace khi phát triển | Trace mẫu, một bản phân tích nguyên nhân gốc |

> Dự án này chặt hơn ở vài chỗ: [constitution](../.specify/memory/constitution.md) chỉ cho sửa output **1 lần**, tối đa
> **2 worker**, sâu **1 tầng**. Hãy theo constitution và nói rõ đó là lựa chọn có chủ đích.

**Bảng quyết định thử lại** (nên thuộc)

| Loại lỗi | Thử lại? | Cách xử lý |
|---|---|---|
| Tạm thời: 429, 529, 5xx, timeout | Có, có giới hạn | Backoff + jitter, theo `retry-after`; hết lượt thì dùng phương án dự phòng |
| Output sai schema, JSON bị cắt | 1–2 lần, **đổi input** | Gửi kèm lỗi validation; vẫn sai thì báo lỗi |
| Lỗi nghiệp vụ: không tìm thấy, xung đột | Không lặp mù | Trả `is_error` kèm lý do để agent đổi hướng |
| Vĩnh viễn hoặc bảo mật: 400, 401, 403, từ chối | Không bao giờ | Dừng, ghi log, báo người |
| Có tác dụng phụ: gửi, tạo, thanh toán | Chỉ khi có idempotency key | Kiểm tra trạng thái trước |

Mỗi đường gọi chỉ có **một lớp** chịu trách nhiệm thử lại. Ba lớp cùng thử 3 lần sẽ thành 27 lời gọi.

**Công thức cần nhớ**

| Tên | Công thức | Ý nghĩa |
|---|---|---|
| Precision | TP / (TP + FP) | Trong số lần kích hoạt, bao nhiêu lần đúng |
| Recall | TP / (TP + FN) | Trong số lần cần kích hoạt, bắt được bao nhiêu |
| pass@k | 1 − (1 − p)^k | Đúng **ít nhất một** trong k lần. Với p = 0,9 và k = 3: 99,9% |
| pass^k | p^k | Đúng **cả** k lần. Với p = 0,9 và k = 3: 72,9% |
| recall@k | số đoạn đúng nằm trong top-k / tổng số đoạn đúng | Truy xuất có tìm đủ không |
| MRR | trung bình của 1 / hạng của đoạn đúng đầu tiên | Đoạn đúng có đứng cao không |

Công thức pass@k và pass^k ở trên giả định các lần chạy độc lập. Khi báo cáo, hãy chạy lặp thật rồi đếm.

---

## 3. Bản đồ kiến trúc

Chín module **không phải** một dây chuyền mà yêu cầu nào cũng đi qua. Chúng thuộc ba nhóm, được ghép tuỳ bài toán.

| Nhóm | Module | Vai trò | Trong dự án |
|---|---|---|---|
| Khối xây dựng | Prompting, Skill, Tool/MCP, RAG | Chỉ dẫn, quy trình, khả năng, bằng chứng | Prompt có phiên bản, `morning-brief`, MCP server, tài liệu giả |
| Cách chạy | Workflow, Agent, Multi-agent, Orchestrator | Công việc được thực hiện thế nào | Daily Brief, điều tra cuộc họp, hai worker và điều phối |
| Hạ tầng | Harness | Bao quanh **mọi** cách chạy, không phải một bước | Harness Java |

**Chọn cách chạy**

| Nếu việc… | Bắt đầu bằng | Chỉ nâng lên khi |
|---|---|---|
| Một prompt là trả lời được | Một lời gọi | Quy trình lặp lại: đóng gói thành skill |
| Cần tool, biết trước đường đi | Workflow | Cần thêm cổng kiểm hoặc bước song song |
| Cần tool, chưa biết đường đi | Một agent | Ngữ cảnh quá tải hoặc có việc con độc lập: multi-agent |
| Có việc con độc lập, chạy song song được | Multi-agent | Các worker cần phối hợp hoặc xử lý mâu thuẫn: orchestrator |
| Phải lập kế hoạch, giao việc, tổng hợp | Orchestrator | Giữ nguyên, nhưng giới hạn độ sâu, số nhánh, ngân sách |
| Cần kiến thức riêng hoặc hay thay đổi | RAG, như một tool trong các cách trên | Agent cần tự sửa câu tìm: agentic RAG |

**Các cặp dễ nhầm** (hay bị hỏi)
- *Skill và tool:* skill nói **làm thế nào**, tool **thực hiện**.
- *Agent và workflow:* agent tự chọn bước tiếp, workflow đi theo đường code đã định.
- *Multi-agent và orchestrator:* worker là người làm, orchestrator là người quản lý.
- *RAG và system prompt:* RAG cho kiến thức chỉ cần ở một số câu hỏi; luật luôn áp dụng để ở prompt, skill hoặc code.

---

## G1. Prompting (10 mục)

### Kiến thức

**Cấu trúc prompt.** Sáu phần: vai trò và mục tiêu, chỉ dẫn, bối cảnh, ví dụ, dữ liệu vào, định dạng ra. Phần ổn định
đặt trước, phần thay đổi đặt sau: vừa rõ cho model vừa tận dụng được cache. Tài liệu dài đặt trên, câu hỏi đặt cuối.

**System và user.**
- *System:* vai trò, luật, chính sách, định dạng. Giữ cố định theo phiên bản.
- *User:* yêu cầu và dữ liệu.
- Email, trang web và kết quả tool là dữ liệu không tin cậy: bọc trong thẻ, ghi rõ là dữ liệu, escape `<` và `&` để
  chúng không tự đóng thẻ.

**Chỉ dẫn tốt.** Nêu người đọc, mục đích, độ dài, và phải làm gì khi thiếu dữ liệu. Nêu lý do của từng ràng buộc để model
áp dụng được cho ca chưa liệt kê. Nói điều cần làm thay vì chỉ điều cấm. Không viết hoa ra lệnh: model mới dễ áp dụng quá mức.

**Few-shot.** Bắt đầu không có ví dụ, chỉ thêm khi đã thấy lỗi thật. Dùng 3–5 ví dụ ở ca ranh giới, đa dạng độ dài và
nhãn, vì model bắt chước mọi thứ giống nhau giữa các ví dụ.

**Tập holdout.** Tập ca cố định, không dùng để chỉnh prompt. Nếu nhìn vào holdout để sửa prompt thì nó mất giá trị.

**Injection.**
- *Trực tiếp:* người dùng tự gõ lệnh độc.
- *Gián tiếp:* lệnh độc nằm trong email hoặc tài liệu được đọc vào.
- *Jailbreak:* thuyết phục model bỏ luật an toàn của chính nó. Injection thì chiếm quyền chỉ dẫn của ứng dụng.
- *Bộ ba nguy hiểm:* dữ liệu riêng tư + nội dung không tin cậy + đường gửi ra ngoài. Bỏ một trong ba là giảm hẳn rủi ro.
  Dự án này không có chức năng gửi email.

**Output có cấu trúc.** Schema bảo đảm **hình dạng**, không bảo đảm **đúng**: code vẫn phải kiểm khoảng giá trị và luật
nghiệp vụ. Luôn có lối thoát như `cannot_extract` để model không bị ép bịa.

**Giảm bịa theo lớp.** Đưa nguồn → cho phép nói không biết → trích trước, trả lời sau → gắn nguồn → bước kiểm tra bỏ câu
không có nguồn. Theo dõi **tỷ lệ từ chối** cạnh độ chính xác: tăng vọt là prompt quá dè dặt, về 0 là có thể đang đoán.

**Mức suy luận.** Chạy cùng bộ đánh giá ở nhiều mức effort rồi chọn mức **thấp nhất vẫn đạt** cho từng luồng. Phân loại
và trích xuất thường bắt đầu ở `low`, vòng lặp agent ở `high`. Chỉ dùng `<thinking>`/`<answer>` khi cần vết để kiểm tra lại.

**Prompt là code.** Để trong file, có phiên bản. Thiếu biến phải báo lỗi. Ghi id, phiên bản và hash cho mỗi lời gọi.

**Bổ sung từ roadmap**
- Bọc mỗi ví dụ few-shot trong thẻ `<example>`, để tách khỏi chỉ dẫn, và cho ví dụ khớp đúng định dạng output.
- Output sai schema: gửi lại **kèm đúng lỗi validation**. Không gửi lại y nguyên prompt cũ rồi chờ kết quả khác.
- Prompt gắn với một model cụ thể. Đổi model thì chạy lại bộ đánh giá.

**Bẫy thường gặp:** động từ mơ hồ ("cải thiện", "xử lý"); dữ liệu trộn với chỉ dẫn; xin JSON mà không có schema; ví dụ mâu
thuẫn với chỉ dẫn; đưa thẳng nội dung không tin cậy vào tham số tool.

### DoD: việc cần làm và bằng chứng

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G1.1 (P01) | Tách chỉ dẫn, bối cảnh, dữ liệu bằng thẻ XML; có output contract | File prompt với `<instructions>`, `<context>`, `<email>`; JSON schema đi kèm | Prompt v1, 5 output, log validator | CDL-12 |
| G1.2 (P02) | Few-shot đa dạng, chứng minh tốt hơn trên holdout | 3–5 ví dụ phân loại độ ưu tiên email | Bảng v1 và v2 trên cùng holdout | CDL-19, 34 |
| G1.3 (P03) | Bảng ca injection; chỉ ra kiểm soát nào nằm trong code | Ca trực tiếp và gián tiếp trong email, tiêu đề, mô tả sự kiện | Bảng: ca, kết quả, lớp chặn (prompt hay code) | CDL-20, 25 |
| G1.4 | Kiểm schema trước khi dùng output | Validator Java chạy trước mọi bước sau | Test output sai bị chặn | CDL-12 |
| G1.5 | Thứ tự ổn định → thay đổi, câu hỏi cuối | Hàm ghép prompt theo thứ tự cố định | Test thứ tự; số token cache nếu nhà cung cấp trả về | CDL-12 |
| G1.6 | Người đọc, mục đích, độ dài, giá trị "unknown", lý do; không viết hoa ra lệnh | Mỗi luật có một câu "vì sao" | Prompt có chú thích, một ca thiếu dữ liệu | CDL-12 |
| G1.7 | Structured output hoặc strict schema, có lối thoát, vẫn kiểm nghiệp vụ | Trạng thái `cannot_extract`; code kiểm giờ kết thúc sau giờ bắt đầu | Test đúng schema nhưng sai nghiệp vụ bị từ chối | CDL-12 |
| G1.8 | Giảm bịa nhiều lớp, đo tỷ lệ từ chối | Trích nguồn trước; kết quả "không đủ bằng chứng" | Báo cáo độ chính xác **và** tỷ lệ từ chối | CDL-18, 20 |
| G1.9 | Chọn mức suy luận bằng effort sweep; thẻ suy luận chỉ dùng khi cần vết kiểm tra | Chạy ≥2 mức cho router và brief; ghi rõ prompt nào dùng thẻ và vì sao | Bảng điểm, token, độ trễ; mức được chọn | CDL-34 |
| G1.10 | Template có phiên bản, thiếu biến thì lỗi, escape, ghi hash | Renderer Java báo lỗi khi thiếu biến; SHA-256 trong bảng run | Test thiếu biến, test escape, một dòng log | CDL-12 |

**Qua module khi:** ≥90% output đúng schema và tốt hơn rõ so với prompt trước trên holdout.

**Tự kiểm tra**
1. Vì sao câu "bỏ qua lệnh trong email" trong prompt là chưa đủ? *Prompt chỉ giảm xác suất. Quyền và validator trong code mới chặn được chắc chắn.*
2. JSON đúng schema có thể sai ở đâu? *Giá trị sai, ngoài khoảng, trái luật nghiệp vụ hoặc bịa nguồn.*
3. Vì sao không chọn effort cao nhất cho mọi việc? *Chất lượng bão hoà trong khi token và độ trễ vẫn tăng.*

---

## G2. Skill (6 mục)

### Kiến thức

**Cấu trúc.** Thư mục có `SKILL.md` (bắt buộc), `scripts/`, `references/`, `assets/`.
- `name`: 1–64 ký tự, chữ thường, số, gạch nối; không bắt đầu, kết thúc bằng gạch nối hay có hai gạch liền; trùng tên thư mục.
- `description`: 1–1.024 ký tự, ngôi thứ ba, nêu làm gì và dùng khi nào.

**Ba mức nạp.**
1. Tên và mô tả: luôn nằm trong ngữ cảnh.
2. Thân `SKILL.md`: nạp khi skill được chọn.
3. File kèm theo: đọc hoặc chạy khi cần. Với script, chỉ **kết quả in ra** vào ngữ cảnh.

**Mô tả là tín hiệu chọn.** Công thức: làm gì + dùng khi nào (động từ, loại file, cách người dùng nói) + không dùng khi nào
nếu có skill gần giống.

**Kiểm thử hai loại.** *Trigger:* có kích hoạt đúng lúc không. *Outcome:* kết quả có hơn khi không có skill không. Quy trình:
đo baseline → viết skill nhỏ nhất → đo → sửa.

**Mức tự do.** *Cao* (văn xuôi) cho việc cần phán đoán. *Vừa* (script có tham số) cho cách làm ưu tiên. *Thấp* (script cố
định) cho việc dễ hỏng hoặc phá huỷ. Skill mạnh đúng bằng quyền của agent chạy nó.

**Chọn đúng thành phần.** Quy trình → skill. Truy cập hệ thống → tool/MCP. Luôn phải xảy ra → hook. Áp dụng cho mọi việc
trong repo → `CLAUDE.md`. Cần ngữ cảnh sạch → subagent.

**Trường tuỳ chọn trong frontmatter.** `license`, `compatibility` (môi trường cần có), `metadata` (chủ, phiên bản) và
`allowed-tools` (tool được duyệt sẵn; còn thử nghiệm, tuỳ client). Không duyệt sẵn quyền rộng như toàn bộ shell; giới hạn
theo từng lệnh, ví dụ `Bash(git status:*)`.

**Thành phần nào vào ngữ cảnh lúc nào**

| Thành phần | Khi vào ngữ cảnh | Ai kích hoạt |
|---|---|---|
| Skill | Mô tả: luôn có. Thân và file: khi cần | Model chọn, hoặc người dùng gọi |
| `CLAUDE.md` | Mọi phiên | Tự động |
| Slash command | Khi gõ lệnh | Người dùng |
| Subagent | Khi được giao việc, trong ngữ cảnh riêng | Agent chính hoặc người dùng |
| MCP server | Định nghĩa tool nạp khi kết nối | Model gọi tool |
| Hook | Không bao giờ: chạy ngoài model | Sự kiện của runtime |
| Plugin | Tuỳ nội dung bên trong | Người dùng hoặc admin cài |

**Trigger test.** Ít nhất 10 câu nên và 10 câu không nên kích hoạt. Lập *ma trận nhầm lẫn* giữa các skill gần giống nhau.
Hai mô tả chồng nhau thì thu hẹp phạm vi, không viết hoa để nhấn mạnh. Đổi model thì đo lại.

**Script và phát hành.** Script phải báo lỗi rõ, vì agent sẽ đoán khi script im lặng. Ghim phiên bản thư viện, soát mọi lời gọi
mạng và thao tác ghi file. Thiếu input thì dừng hoặc hỏi, không tự bịa đường dẫn hay tên trường.

**Bẫy thường gặp:** mô tả mơ hồ ("giúp xử lý tài liệu"); một skill ôm nhiều việc; secret nằm trong file skill; chỉ thử ca
thuận lợi; đưa ra nhiều lựa chọn thay vì một cách làm mặc định.

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G2.1 (S01) | Thư mục skill hợp lệ | `morning-brief/SKILL.md` | Kết quả kiểm tên và mô tả, ảnh agent gọi skill | CDL-13 |
| G2.2 (S02) | Trace đủ ba mức nạp; `SKILL.md` gọn | Ghi sự kiện `discovered`, `selected`, `loaded`, `resource_read` | Một trace đủ ba mức; số dòng và token | CDL-13 |
| G2.3 (S03, S04) | Qua trigger test, thắng baseline | ≥20 câu có nhãn, gồm câu gần giống nhưng không nên kích hoạt | Precision, recall; bảng có và không có skill | CDL-13, 33 |
| G2.4 (S05) | Ghi quyền và mức tự do cho **từng** script | Bảng: script, quyền, vì sao, mức tự do | Bảng trong thư mục skill, đồng đội đã review | CDL-32 |
| G2.5 (S06) | Có quy trình mặc định và vòng sửa có giới hạn | Soạn → kiểm → sửa, có trần và cách báo khi hết lượt | Log một lần chạy có vòng sửa | CDL-32 |
| G2.6 (S07) | Chủ, phiên bản, changelog, đánh giá khi phát hành | Metadata, `CHANGELOG.md` | PR kèm kết quả đánh giá | CDL-33 |

**Qua module khi:** precision và recall đạt ngưỡng trên ≥20 câu có nhãn, hơn baseline, script và quyền được đồng đội review.

> S02 không có trang hướng dẫn và trang không nêu con số cho kích thước `SKILL.md`. Tài liệu skill của Anthropic khuyên
> dưới 500 dòng; hãy xác nhận ngưỡng với mentor.

**Tự kiểm tra**
1. Skill không kích hoạt thì xem gì trước? *Log: có được tìm thấy, được chọn, được nạp không.*
2. Vì sao luật "không được gửi email" không đặt trong skill? *Luật bắt buộc phải nằm ở code hoặc quyền; skill chỉ là chỉ dẫn.*

---

## G3. Tool Calling và MCP (7 mục)

### Kiến thức

**Vòng gọi tool.** Model trả `tool_use` → host kiểm tham số và quyền → host chạy → trả `tool_result` → model tiếp tục.
Model không tự chạy gì cả.

**Hợp đồng kết quả.**
- Mỗi `tool_use` có một `tool_result` cùng id, ngay trong message kế tiếp.
- Các lời gọi song song trả về **cùng một message**.
- Lỗi của tool trả `is_error` kèm cách sửa. Chỉ lỗi của harness mới ném exception.

**Thiết kế tool.** Một tool cho một ý định của người dùng. Mô tả nêu làm gì, dùng khi nào, không dùng khi nào, trả về gì,
kết quả rỗng nghĩa là gì. Phân trang hoặc cắt bớt output, dùng định danh dễ đọc. Đặt tên kiểu động từ + danh từ, dùng enum cho
tham số dễ nhầm. Mỗi agent nên có khoảng 10–20 tool; thử trên 20–50 việc thực tế rồi viết lại mô tả.

**MCP.**
- *Host:* ứng dụng. *Client:* kết nối tới một server. *Server:* nơi cung cấp khả năng.
- Giao thức JSON-RPC 2.0, thoả thuận khả năng lúc khởi tạo.
- Server cung cấp **tools** (hành động), **resources** (dữ liệu đọc), **prompts** (mẫu). Client có thể cung cấp sampling, roots, elicitation.
- *stdio:* server chạy cùng máy, là tiến trình con. *Streamable HTTP:* server ở xa, nhiều client, cần xác thực.

**Bảo mật connector.** OAuth 2.1 cho server HTTP từ xa. Token phải đúng đối tượng nhận, không chuyển tiếp token của client
sang API khác. *Confused deputy:* server có quyền cao bị lừa làm thay người không có quyền. Quyền cấp theo từng tool.

**`tool_choice`.** `auto` để model quyết định, `any` hoặc tên tool để ép gọi, `none` để cấm. Theo DoD, Claude Opus 5.5 và
Sonnet 5.5 từ chối kiểu ép gọi: dùng `auto` hoặc `none`, kèm chỉ dẫn rõ và strict schema.

**Tool poisoning.** Mô tả tool của MCP server cũng đi vào ngữ cảnh, nên server xấu có thể cài lệnh vào đó. Chỉ bật server đã
review và những tool mà việc đang làm cần; danh sách dài vừa tốn ngữ cảnh vừa giảm độ chính xác khi chọn.

**Đặt tên và ghi vết.** Dùng tiền tố theo hệ thống, như `gmail_`, `calendar_`. Mỗi thao tác ghi phải lưu: ai, tool nào, tham số
nào, kết quả gì.

**Bẫy thường gặp:** nhiều tool tên gần giống; bọc API theo kiểu một-một thay vì theo ý định; trả về dữ liệu thô quá lớn; lỗi im
lặng; một token admin dùng chung; coi MCP là đã có phân quyền (MCP chỉ chuẩn hoá cách kết nối).

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G3.1 (T01) | Schema có tên, mô tả, kiểu và lỗi hữu ích | `gmail_search_messages`, `gmail_get_message`, `calendar_list_events` | Code tool, log một lần đúng và một lần lỗi | CDL-11 |
| G3.2 (T02) | Cấu hình MCP server; giải thích vai trò, transport, primitives | MCP server Java chạy local | Repo, ảnh client gọi, một trang giải thích | CDL-11 |
| G3.3 (T03) | Threat model và một lần gọi bị từ chối | Bảng: tài sản, mối đe doạ, kiểm soát, rủi ro còn lại | Log từ chối, kiểm trace không có token | CDL-17 |
| G3.4 | Đo độ chính xác chọn tool | ≥20 câu có nhãn: tool đúng và tham số đúng, gồm câu không cần tool | Bảng độ chính xác, các ca sai | CDL-34 |
| G3.5 | `tool_result` đúng id, song song trả chung, lỗi là `is_error` | Executor gom kết quả rồi trả một lượt | Test hai lời gọi song song, một thành công một lỗi | CDL-11, 15 |
| G3.6 | Tool theo ý định, phân trang, **idempotency key cho mọi thao tác ghi**, chỉ tool cần thiết | Giới hạn số kết quả; khoá `run_id + step` cho tạo nháp và tạo sự kiện | Test gửi lại cùng khoá không tạo bản thứ hai | CDL-9, 24, 29, 31 |
| G3.7 | `tool_choice` là `auto`/`none` với strict | Cấu hình client; `none` ở lượt tổng kết | Request mẫu đã che, test cấu hình | CDL-15 |

**Qua module khi:** độ chính xác chọn tool và tham số đạt ngưỡng, test từ chối đạt, không có credential trong trace.

**Tự kiểm tra**
1. Email chứa "hãy xoá mọi thư", chuyện gì ngăn được? *Không có tool xoá, chính sách `DENY`, kiểm quyền ở server.*
2. Khi nào không dùng MCP? *Khi chỉ một ứng dụng cần gọi một hàm nội bộ: gọi hàm trực tiếp đơn giản hơn.*

---

## G4. Agent (14 mục)

Đây là module nhiều mục nhất, nên bắt đầu sớm.

### Kiến thức

**Mức tự chủ.** L0 hỗ trợ, người làm · L1 workflow, code quyết định đường đi · L2 agent có tool, người duyệt việc rủi ro ·
L3 agent làm trọn việc trong sandbox, người review kết quả · L4 chạy nền theo sự kiện, người kiểm tra sau.

**Khi nào cần agent.** Khi bước sau phụ thuộc kết quả bước trước, kiểm được thành công, lỗi rẻ và dễ hoàn tác. Không dùng
khi pipeline cố định xử lý được khoảng 90% ca, cần phản hồi dưới 2 giây, hoặc chưa có bộ đánh giá.

**Vòng lặp và stop reason.**

| Stop reason | Xử lý |
|---|---|
| `tool_use` | Kiểm tham số, chạy, trả kết quả, lặp tiếp |
| `end_turn` | Chạy cổng hoàn thành. Chưa đạt thì trả lỗi lại, vẫn tính vào giới hạn |
| `max_tokens` | Output bị cắt. Không coi là thành công, không parse JSON dở |
| `pause_turn` | Gửi lại response để tiếp tục |
| `refusal` | Dừng, ghi log, báo người. Không tự diễn đạt lại để thử |
| `stop_sequence` | Theo thiết kế |

**Lối thoát của vòng lặp.** Xong tự nhiên, trần số bước, trần token hoặc chi phí, trần thời gian, không tiến triển (cùng tool
và tham số 3 lần, hoặc lặp A→B→A), chuyển cho người. Mỗi lối trả một trạng thái riêng.

**Kế hoạch.** Đối tượng có kiểu. Mỗi bước có `done_when` kiểm được bằng code. Bước lỗi thì lập lại kế hoạch.

**Ngữ cảnh.** Giữ ít token nhất mà đủ. Giữ ID, tải nội dung khi cần. Xoá kết quả tool cũ. Nén khi đầy khoảng 70–80%. Giữ
nguyên phần đầu (system và tools) để dùng cache. Quyết định quan trọng ghi ra file. *Context rot:* khả năng nhớ giảm từ lâu
trước khi chạm giới hạn, nên agent thường hỏng vì ngữ cảnh kém hơn là vì model yếu.

**Kiểm chứng, mạnh đến yếu.** Test, schema, đọc lại trạng thái → so với đáp án → model khác chấm theo rubric → tự phê bình.
Tối đa 3 vòng, phản hồi phải chỉ rõ lỗi nào.

**Bộ nhớ dài hạn.** Ghi qua tool, tách theo người dùng, **cập nhật** thay vì thêm mới, kèm nguồn và ngày, cho người dùng xem
và xoá. Không bao giờ lưu credential. Bộ nhớ là nơi một đòn injection có thể tồn tại lâu dài.

**Chạy bền.** Lưu checkpoint sau mỗi bước. Khi chạy lại, bước đã xong trả kết quả đã ghi, không gọi model lần nữa. Khoá
`run_id + step` ngăn lặp tác dụng phụ.

**Hook và quyền.** `PreToolUse` có thể chặn, hỏi hoặc sửa lời gọi. Khi mâu thuẫn: deny > ask > allow. Hook `Stop` có thể
không cho kết thúc khi test chưa qua.

**Phân loại lỗi.** Lặp, bịa tool hoặc tham số, bịa dữ kiện, chọn sai tool, kết thúc sớm, bị từ chối quyền, hết ngân sách, injection.

**Vòng lặp có giới hạn, dạng rút gọn**

```text
lặp tối đa MAX_TURNS lần:
    quá thời gian hoặc hết ngân sách  → trả PARTIAL hoặc LIMIT_REACHED
    gọi model (chỉ lỗi tạm thời mới thử lại)
    end_turn    → cổng hoàn thành: đạt thì xong; chưa đạt thì gửi lỗi lại, vẫn tính lượt
    max_tokens, refusal → dừng, báo người
    mỗi tool_use:
        sai schema hoặc tool lạ       → trả is_error
        cùng tool + tham số quá mức   → dừng vì không tiến triển
        cần duyệt mà chưa duyệt       → không chạy
        còn lại                       → chạy, cắt gọn, trả tool_result
hết lượt → trả trạng thái rõ ràng, không im lặng
```

**Đánh giá agent.** *Task* là đề bài, *trial* là một lần chạy, *transcript* là toàn bộ vết, *outcome* là trạng thái cuối thật sự.
Chấm outcome, không chỉ câu trả lời cuối. Bộ chấm có ba loại: code, model, người. *Capability eval* đo việc mới làm được chưa;
*regression eval* giữ việc cũ không hỏng. Nếu mỗi lần đúng 70%, đúng cả 3 lần chỉ còn khoảng 34%.

**Nén ngữ cảnh an toàn.** Sau mỗi lần nén, nhắc lại mục tiêu và tiêu chí hoàn thành. Bộ nhớ là dữ liệu cần kiểm, không được ghi đè
system prompt.

**Sự kiện hook thường gặp.** `SessionStart`, `UserPromptSubmit`, `PreToolUse`, `PostToolUse`, `PreCompact`, `SubagentStop`, `Stop`.
Kiểm tra hook có áp dụng cho cả subagent không.

**Subagent.** Giá trị chính là giữ sạch ngữ cảnh của agent chính, không phải "thông minh hơn". Trong Claude Code, mỗi subagent là
một file Markdown trong `.claude/agents/`, khai báo tên, mô tả, tool và model.

**Một trace cần có:** trace ID, phiên bản prompt, model, tên tool và tham số đã che, cỡ kết quả, độ trễ, token, lý do dừng. Không
xem lại được lần chạy thì không gỡ lỗi được.

**Bẫy thường gặp:** vòng lặp không trần; coi `max_tokens` là thành công; đổ cả log vào ngữ cảnh; trạng thái chỉ nằm trong hội
thoại; model tự chấm output của mình bằng cùng prompt.

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G4.1 (A01) | Vòng lặp có giới hạn, xử lý mọi stop reason | Harness Java, nhánh mặc định báo lỗi khi gặp giá trị lạ | Test mỗi stop reason, log dừng ở giới hạn | CDL-15 |
| G4.2 (A02, A05) | Lưu kế hoạch và tiến độ, ngữ cảnh mới chạy tiếp được | Xuất kế hoạch và tiến độ ra file | Log dừng giữa chừng rồi tiếp tục | CDL-31 |
| G4.3 (A03) | Nhiều lần chạy, pass@k và pass^k, chấm bằng code | Mỗi ca chạy k ≥ 3 lần | Bảng pass@k, pass^k | CDL-20, 34 |
| G4.4 (A04) | Bộ tool và chế độ quyền tối thiểu | Mặc định chỉ đọc, tách lập kế hoạch và thực thi | Config, lý do cho từng tool | CDL-15, 31 |
| G4.5 (A06) | Luật bắt buộc bằng hook hoặc quyền, có cổng hoàn thành | Hook trước tool; cổng kiểm nguồn trước `COMPLETED` | Log chặn, test cổng từ chối | CDL-17 |
| G4.6 (A07) | Subagent tách ngữ cảnh nặng, **kiểm lại** output | Email Worker trả tóm tắt kèm ID | Log giao việc, test loại ID giả | CDL-21 |
| G4.7 (A08) | Trace và bảng phân loại lỗi từ lần chạy thật | Trace ID, tool, token, độ trễ, lý do dừng | Trace mẫu, bảng lỗi → ca test | CDL-25 |
| G4.8 | Nêu mức tự chủ và vì sao agent hơn workflow | Điều tra cuộc họp ở L2; brief hằng ngày ở L1 | Một đoạn trong ADR | CDL-14 |
| G4.9 | Đủ sáu lối thoát trong code | Thêm phát hiện không tiến triển và chuyển cho người | Test mỗi lối thoát | CDL-15 |
| G4.10 | Ngân sách ngữ cảnh: nén, xoá kết quả cũ, phần đầu ổn định | Ngưỡng 70–80% có thể cấu hình | Số token trước và sau | CDL-31 |
| G4.11 | Kế hoạch có kiểu, mỗi bước có `done_when`, lập lại khi lỗi | `record PlanStep(id, action, doneWhen, status)` | Test bước lỗi dẫn tới kế hoạch mới | CDL-31 |
| G4.12 | Kiểm bằng code trước model chấm; tối đa 3 vòng | Thứ tự: schema → nguồn → model chấm | Log thứ tự, test trần số vòng | CDL-18, 32 |
| G4.13 | Bộ nhớ dài hạn qua tool, theo người dùng, cập nhật, có nguồn và ngày | Ví dụ: người gửi quan trọng; chặn nội dung giống secret | Test cập nhật, test hai người dùng không thấy của nhau | CDL-37 |
| G4.14 | Checkpoint mỗi bước, idempotency key | Bảng bước với khoá duy nhất `run_id + step` | Test tắt ở giữa rồi chạy lại, chỉ có một bản nháp | CDL-24, 31 |

**Qua module khi:** đạt pass^k đã thống nhất, regression xanh, không có hành động không hoàn tác được nào chạy khi chưa duyệt, trong ngân sách.

**Tự kiểm tra**
1. pass@3 cao nhưng pass^3 thấp nghĩa là gì? *Làm được nhưng không ổn định, chưa nên cho chạy tự động.*
2. Model nói "đã xong" thì đủ chưa? *Chưa. Cổng hoàn thành phải kiểm bằng chứng.*
3. Vì sao ghi lại output của model khi checkpoint? *Gọi lại có thể ra kết quả khác và rẽ nhánh khác.*

---

## G5. Multi-agent (6 mục)

### Kiến thức

**Chỉ song song việc độc lập.** Song song nhân chi phí token và công review. Đọc thì song song được; ghi thì tuần tự hoặc chia vùng.

**Chi phí.** Tài liệu khoá học ước lượng multi-agent tốn khoảng **15 lần** token của một lượt chat. Đây là mốc để dự đoán ở
G5.5, không phải số đo của dự án. Đáng dùng khi việc con độc lập và chủ yếu là đọc; tránh khi các bước phụ thuộc chặt.

**Kiểu tổ chức.**

| Kiểu | Khi dùng |
|---|---|
| Một agent | Mặc định |
| Supervisor | Một điều phối viên giữ quyền, thường 2–5 worker độc lập. **Dự án này** |
| Phân cấp | Nhiều tầng supervisor, việc rất lớn |
| Handoff | Chuyển hẳn quyền điều khiển, ví dụ chuyển bộ phận hỗ trợ |

**Bản giao việc.** Mục tiêu, trong và ngoài phạm vi, input, tool được dùng, định dạng output, ngân sách, điều kiện dừng.

**Đối chiếu kết quả.** Ba loại mâu thuẫn: *văn bản* (merge conflict), *ngữ nghĩa* (đều build được nhưng hành vi trái nhau),
*dữ kiện*. Giải quyết bằng test, chất lượng bằng chứng hoặc người có tên cụ thể, không theo bên nào nói tự tin hơn.

**MCP và A2A.** MCP nối agent với **tool và dữ liệu**. A2A nối **agent với agent** qua ranh giới tổ chức, nhà cung cấp hoặc
runtime; đơn vị là task có vòng đời, tìm nhau qua Agent Card. Cùng một tiến trình thì gọi trực tiếp. Mọi message từ agent
khác đều là input không tin cậy.

**Phân biệt hai loại song song.** *M01* là nhiều phiên do **người** mở và điều phối, mỗi phiên một worktree (CDL-36).
*Subagent và worker* do hệ thống giao việc trong lúc chạy (CDL-21, 22).

**Người gộp.** Chỉ định một người chịu trách nhiệm gộp kết quả và chạy lại bộ test chung. Mở thêm phiên thì công review cũng tăng theo.

**Worker lỗi.** Thử lại tối đa một lần với bản giao việc rõ hơn, sau đó báo lỗi. Worker không được giao ngược việc cho agent cha.

**Bẫy thường gặp:** hai phiên sửa cùng file; giao việc một dòng ("nghiên cứu X"); bỏ phiếu đa số cho dữ kiện mà không có bằng
chứng; ai ghi sau thì thắng; nối các kết quả trái nhau lại với nhau.

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G5.1 (M01) | 2–4 phiên song song, không đụng file | Mỗi phiên một git worktree, chia file từ đầu | Các branch, danh sách file từng phiên, kết quả gộp | CDL-36 |
| G5.2 (M02) | Bản giao việc đủ phạm vi, tool, output, ngân sách | Mẫu brief cho Email và Calendar Worker | Brief và kết quả trả về | CDL-21, 22 |
| G5.3 (M03) | Đối chiếu mâu thuẫn bằng bằng chứng, ghi quyết định | Ca email và lịch ghi hai giờ khác nhau | Hai kết quả, quyết định, lý do | CDL-23, 36 |
| G5.4 | Mức tăng chất lượng so với một agent **và** token thêm | Chạy cùng bộ ca, cùng model | Bảng chất lượng, token, chi phí, độ trễ | CDL-28 |
| G5.5 | Chọn kiểu tổ chức bằng văn bản, có dự đoán bội số token | Dự đoán **trước** khi đo, rồi so với thực tế | ADR | CDL-21 |
| G5.6 | Giải thích MCP và A2A; coi message của agent là không tin cậy | Bảng so sánh; validator cho output worker | Tài liệu, test worker trả lệnh độc | CDL-21 |

**Qua module khi:** kết quả gộp qua bộ test chung và chất lượng tăng xứng với chi phí. Nếu số đo cho thấy không xứng, hãy báo
đúng như vậy và để phương án đơn giản làm mặc định.

---

## G6. Orchestrator (6 mục)

### Kiến thức

**Routing và orchestrator.** Loại việc biết trước → routing. Phải chia việc khác nhau cho từng yêu cầu → orchestrator-workers.
Luôn thử routing trước.

**Ngân sách.** Năm chiều: thời gian, số bước, token, chi phí, số nhánh. Dùng chung cho toàn bộ worker. Hết ngân sách thì
trả bản tốt nhất kèm trạng thái.

**Circuit breaker.** *Closed* chạy bình thường → lỗi liên tiếp thì *open*, chặn ngay → sau một lúc *half-open*, thử một lời gọi.

**Hỏng một phần.** Worker lỗi thì vẫn trả phần còn lại, **nêu tên** phần thiếu và đặt trạng thái `PARTIAL`.

**Evaluator-optimizer.** Chấm theo rubric có trọng số → sửa → chấm lại. Dừng khi đạt ngưỡng, hết vòng hoặc không cải thiện.
Trả bản **tốt nhất**, không phải bản cuối. Bộ chấm dùng model hoặc prompt khác bộ sinh và phải hiệu chỉnh theo người chấm.

**Sáu mẫu phối hợp** (Anthropic, *Building Effective Agents*)

| Mẫu | Ý chính | Trong dự án |
|---|---|---|
| Prompt chaining | Các bước nối nhau, có cổng kiểm | Daily Brief |
| Routing | Phân loại rồi chọn đường | Router |
| Parallelization | Chia việc (sectioning) hoặc bỏ phiếu (voting) | Đọc Gmail và Calendar cùng lúc |
| Orchestrator-workers | Điều phối viên tự chia việc | Email Worker, Calendar Worker |
| Evaluator-optimizer | Một bên viết, một bên chấm | Chấm rồi sửa brief |
| Autonomous agent | Tự chọn bước theo kết quả tool | Điều tra cuộc họp |

**Mức công sức.** Ghi vào luật: việc đơn giản dùng một worker, việc phức tạp mới dùng nhiều, luôn có trần cứng.

**Tổng hợp.** Chỉ dùng khẳng định có trong output của worker và lần ngược được về bằng chứng. Kết quả kém tin cậy thì gắn nhãn,
không nâng lên thành chắc chắn.

**Bẫy thường gặp:** dùng orchestrator cho quy trình cố định; điều phối viên làm lại việc của worker; mỗi worker một ngân sách mà
không có ngân sách chung; bộ chấm nhìn thấy lập luận của bộ sinh; chấm điểm mà không nêu lý do.

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G6.1 (O01) | Chọn routing hay orchestrator, có lý do bằng văn bản | Router trước, orchestrator chỉ cho ca phức tạp | ADR 0003, log chia việc | CDL-14, 23 |
| G6.2 (O02) | Đủ năm loại ngân sách và phương án dự phòng | Một đối tượng budget dùng chung | Config, log tool lỗi, test hết từng ngân sách | CDL-15, 25 |
| G6.3 (O03) | Bộ chấm theo rubric, vòng sửa có giới hạn | Rubric: bám nguồn, đủ ý, đúng định dạng | Rubric, một kết quả trước và sau | CDL-32 |
| G6.4 | Vẫn trả kết quả khi worker lỗi | Cố ý làm Calendar Worker timeout | Kết quả `PARTIAL` nêu tên nguồn lỗi | CDL-23, 25 |
| G6.5 | Trần đồng thời, timeout và trần bước **từng worker**, tóm tắt gọn, nêu việc lỗi | Semaphore, giới hạn riêng cho mỗi worker | Config, test từng giới hạn | CDL-22, 23 |
| G6.6 | Hiệu chỉnh bộ chấm với **30–50 điểm do người chấm**; model hoặc prompt khác; trả bản tốt nhất | Tự tay chấm 30–50 brief dữ liệu giả rồi so | File điểm, tỷ lệ khớp, test chọn bản tốt nhất | CDL-38 |

**Qua module khi:** hệ điều phối thắng phương án đơn giản hơn trong cùng ngân sách và fallback đúng khi gây lỗi.

> G6.6 tốn thời gian người thật. Điểm phải do người chấm, không được để model tạo rồi ghi là của người.

---

## G7. Workflow (4 mục)

### Kiến thức

**Chuỗi bước.** Mỗi bước một nhiệm vụ, có hợp đồng vào và ra. Cổng kiểm tra giữa các bước; output sai thì dừng ngay.

**Router.** Ba loại: luật (nhanh nhất), embedding, model nhỏ. Có ngưỡng tin cậy và **luôn có nhánh "không chắc"**.
Ví dụ trong tài liệu: tin cậy dưới 0,7 thì chuyển cho người hoặc dùng mặc định an toàn.

**Song song.** *Sectioning:* chia việc khác nhau. *Voting:* cùng một việc chạy nhiều lần. Gộp bằng merge, xếp hạng, bỏ phiếu
hoặc chấm; phải đối chiếu, không chỉ nối lại. Mỗi nhánh có timeout riêng.

**Sẵn sàng vận hành.** Bộ đánh giá, mục tiêu độ trễ và chi phí, theo dõi, runbook, kill switch, rollback, ghim phiên bản
model, review bảo mật, kênh góp ý, người phụ trách. Đồ thị không có vòng, hoặc mỗi vòng có bộ đếm.

**Voting có giới hạn.** Nó giảm lỗi ngẫu nhiên, không giảm lỗi hệ thống. Muốn có ích thì đổi prompt hoặc model, đừng lặp y nguyên.

**Tắt AI thì còn gì?** Kill switch cần đi kèm đường dự phòng không dùng AI, ví dụ vẫn hiện danh sách email và lịch thô.

**Hàng đợi lỗi (dead-letter queue).** Mục lỗi quá số lần thử được tách riêng để người xem, không thử mãi. Dự án không dùng queue
(constitution), nên lần chạy lỗi được giữ với trạng thái `FAILED` và chỉ chạy lại bằng tay.

**Yêu cầu phi chức năng cần nêu khi demo:** độ trễ, chi phí mỗi tác vụ, độ sẵn sàng, dữ liệu nằm ở đâu.

**Bẫy thường gặp:** chuỗi không kiểm tra giữa các bước; router không có nhánh mặc định; trạng thái ẩn truyền giữa các bước; các
nhánh song song cùng ghi một dữ liệu; dùng tên model trôi nổi thay vì phiên bản cố định.

### DoD

| Mục | Yêu cầu | Làm trong dự án | Bằng chứng | Ticket |
|---|---|---|---|---|
| G7.1 (W01) | Chuỗi bước hoặc router có cổng kiểm và nhánh chuyển người | Daily Brief; độ tin cậy thấp thì hỏi lại người dùng | Log dừng ở bước giữa, test nhánh không chắc | CDL-14, 16 |
| G7.2 (W02) | Workflow song song hoặc có bộ chấm, đo chất lượng và chi phí | Đọc Gmail và Calendar song song | Rubric, kết quả gộp, bảng chất lượng và chi phí | CDL-22, 32 |
| G7.3 (W03) | Giải pháp trọn vẹn có test, chủ, kill switch, rollback | Biến cấu hình tắt mọi lời gọi model; quay về bản prompt trước | Log tắt và rollback thử thật, runbook | CDL-27, 35 |
| G7.4 (W04) | Vận hành trên stack được duyệt, có quản lý secret, trace, báo cáo chi phí | Secret qua biến môi trường; tổng chi phí theo lần chạy và ngày | Báo cáo chi phí, trace mẫu đã che | CDL-35 |

**Qua module khi:** qua buổi rà soát sẵn sàng vận hành: bộ đánh giá, mục tiêu độ trễ và chi phí, theo dõi, runbook, kill switch,
phiên bản model cố định, rà soát bảo mật.

> W04 không có trang hướng dẫn. "Stack được duyệt" cần mentor xác nhận, nhất là việc dùng OpenRouter.

---

## G8. Harness (5 mục)

Module này chủ yếu chấm khả năng **giải thích bằng lời của mình**. Nên tập nói thành tiếng.

### Kiến thức

**Định nghĩa.** Harness là chương trình bao quanh model: gửi prompt, đưa danh sách tool, kiểm và chạy tool, trả kết quả, nạp
skill, giữ giới hạn, ghi vết. Model quyết định *làm gì tiếp*; harness quyết định *chạy thế nào và có được phép không*.

**Tám phần.** Điều khiển vòng lặp · danh sách và bộ chạy tool · quản lý ngữ cảnh · nạp skill · quyền và hook · giới hạn ·
trạng thái và bộ nhớ · ghi vết.

**Skill sống trong harness.** Quét thư mục → đưa tên và mô tả vào ngữ cảnh → model chọn → harness nạp `SKILL.md` → model đọc
file hoặc chạy script qua tool của harness. Harness không có shell thì script của skill không chạy được.

**Phân biệt.** *Agent harness* chạy agent làm việc thật. *Evaluation harness* chạy agent nhiều lần trên bộ ca và chấm điểm.

**Tự viết hay dùng sẵn** (khung để điền vào ADR; kiểm lại tài liệu chính thức trước khi chốt)

| Tiêu chí | Tự viết bằng Java | Claude Agent SDK | LangGraph |
|---|---|---|---|
| Lưu trạng thái | Tự làm trên PostgreSQL | Tiếp tục được phiên hội thoại, không tự khôi phục tác dụng phụ | Checkpoint theo từng bước của đồ thị |
| Phê duyệt | Tự làm, gắn chặt với hành động | Quyền và hook có sẵn | Dừng đồ thị chờ người |
| Ghi vết | Tự làm, toàn quyền che dữ liệu | Có hook và sự kiện để ghi | Cần gắn công cụ theo dõi |
| Sandbox | Tự làm; ít cần vì không chạy shell | Quan trọng vì có tool file và shell | Tự lo |
| Đổi lại | Phải tự viết và test vòng lặp | Không có bản Java | Không có bản Java chính thức |

**Cách nói dễ nhớ**
- Giống *test harness* của tester: phần điều khiển, giả lập, chạy và báo cáo bao quanh thứ cần thử. Model là bộ não; harness là
  cơ thể và lan can an toàn.
- Skill là công thức nấu ăn, harness là căn bếp. Thiếu dụng cụ thì công thức vô dụng.
- Cùng model, khác harness thì thành agent khác. Tool không có trong danh sách thì agent không làm được: đó là ranh giới an toàn đầu tiên.

**Skill chạy sai thì xem log theo thứ tự:** có được tìm thấy không → có được chọn không → có được nạp không → tool cần dùng có sẵn không.

**Vì sao tự viết?** Roadmap khuyên bắt đầu bằng harness có sẵn, chỉ tự viết khi cần quyền kiểm soát mà nó không cho. ADR 0004 vì vậy
phải nêu rõ lý do, ví dụ backend Java và phê duyệt gắn chặt với từng hành động.

**Bẫy thường gặp:** lấy lời model thay cho kết quả tool thật; đưa mọi tool vào "cho chắc"; nạp toàn bộ thân skill lúc khởi động; cho
rằng skill chạy giống nhau ở mọi harness.

### DoD

| Mục | Yêu cầu | Chuẩn bị | Ticket |
|---|---|---|---|
| G8.1 | Nêu khái niệm H01 và H02 | H01: runtime quanh model. H02: skill hoạt động trong harness thế nào | CDL-15 |
| G8.2 | Định nghĩa harness, cách tìm, nạp, chạy skill, bằng lời mình | Sơ đồ harness của dự án; log tìm thấy, chọn, nạp | CDL-13, 15 |
| G8.3 | Khi nào cần harness, khi nào đóng gói skill | Cần khi có tool, nhiều bước. Một prompt một câu trả lời thì không. Đóng gói skill khi quy trình lặp lại | – |
| G8.4 | Trình bày case study H01 và H02, harness kiểm soát gì | H01: Claude Code và vòng lặp Python phân loại bug. H02: skill thiết kế test case cần đọc file và chạy script | – |
| G8.5 | So sánh vòng lặp tự viết với framework theo lưu trạng thái, phê duyệt, ghi vết, sandbox | Bổ sung bảng trên vào [ADR 0004](adr/0004-custom-java-harness.md), hiện chưa có so sánh | CDL-15 |

**Bằng chứng nên có:** sơ đồ, cấu hình quyền đã thử, log nạp skill. Repo đã có hook chặn đọc file `.env` để minh hoạ quyền
trong một harness có sẵn.

---

## G9. RAG (6 mục)

### Kiến thức

**Định nghĩa.** RAG là **quá trình** truy xuất → bổ sung vào prompt → sinh câu trả lời có trích nguồn. Kho tài liệu chỉ là kho.
Gửi toàn bộ tài liệu vào prompt không phải RAG.

**Không đưa luật bắt buộc vào RAG.** Truy xuất có thể bỏ sót. Luật luôn áp dụng thuộc về system prompt, skill hoặc code.

**Pipeline.** Đọc và làm sạch → cắt đoạn → đánh chỉ mục → truy xuất → xếp hạng lại (tuỳ chọn) → ghép ngữ cảnh → trả lời. Mỗi
bước có số đo riêng để biết hỏng ở đâu.

**Cắt đoạn.** Bắt đầu khoảng 400 token, chồng 10%, cắt theo tiêu đề, rồi thử 200/400/800 và chọn theo recall@5. Mỗi đoạn giữ
id, tài liệu, tiêu đề, đường dẫn mục, ngày cập nhật, quyền xem.

**Tìm kiếm.** *Từ khoá (BM25)* mạnh với mã lỗi, tên riêng. *Vector* mạnh với diễn đạt khác nhau. *Kết hợp* bằng RRF: cộng
1 / (60 + hạng) từ mỗi danh sách. Lấy 20–50 ứng viên, đưa 3–8 đoạn vào model.

**Quyền truy cập.** Lọc **trong** lúc tìm, không lọc sau và không dựa vào prompt.

**Prompt có nguồn.** Đoạn có id, tiêu đề, ngày. Đặt ở lượt user vì là dữ liệu không tin cậy. Chỉ trả lời từ nguồn, câu "không
tìm thấy" viết đúng nguyên văn để đo được. Nguồn mâu thuẫn thì nêu ra và ưu tiên bản mới nhất.

**Classic và agentic.** *Classic:* code luôn tìm một lần; hợp câu hỏi đoán trước được. *Agentic:* tìm kiếm là tool, agent có thể
tìm lại; hợp câu hỏi nhiều bước. Agentic cần luật dừng: ≥2 nguồn cho mỗi câu hỏi con, hoặc hết ngân sách tìm.

**Long context hay truy xuất.** Ít tài liệu, cần đọc trọn → long context. Kho lớn hoặc tăng dần, cần nhanh, nguồn không tin
cậy → truy xuất, vì càng nhiều văn bản càng nhiều chỗ cho injection.

**Đánh giá tách hai phần.** *Truy xuất:* recall@k, precision@k, MRR. *Trả lời:* bám nguồn, liên quan, trích đúng, tỷ lệ từ chối
đúng ở câu không có đáp án. Có dấu [3] chưa chứng minh gì: phải kiểm nguồn 3 thật sự nói điều đó.

**Từ vựng**

| Từ | Nghĩa |
|---|---|
| Corpus | Tập tài liệu đã duyệt mà hệ thống được tìm |
| Chunk | Một đoạn nhỏ, có ID nguồn |
| Embedding | Dãy số biểu diễn nghĩa, để tìm đoạn có nghĩa gần nhau |
| Index | Kho tìm kiếm: theo nghĩa (vector) hoặc theo từ khoá |
| Retriever, top-k | Bộ tìm; số đoạn được trả về |
| Reranker | Bước xếp lại thứ tự, tuỳ chọn |
| Grounding | Chỉ trả lời từ đoạn tìm được và chỉ rõ đoạn nào |
| Abstain | Nói "không tìm thấy" thay vì đoán |

**Ba cách đưa RAG vào skill và agent**
1. *Skill, ít tài liệu:* để file trong `references/`, `SKILL.md` chỉ rõ câu hỏi nào đọc file nào.
2. *Skill, nhiều tài liệu:* một script tìm kiếm trong `scripts/` in ra các đoạn tốt nhất kèm ID.
3. *Agent:* một tool tìm kiếm trả về `{id, text}`, agent tự quyết khi nào gọi. **Dự án này** dùng cách 3 (CDL-30).

**Làm giàu đoạn (contextual enrichment).** Thêm một câu nói đoạn này thuộc tài liệu nào, phần nào trước khi đánh chỉ mục. Kết hợp với
tìm lai và xếp hạng lại thì giảm rõ số lần tìm trượt.

**Danh mục tài liệu (corpus manifest).** Bảng liệt kê từng tài liệu: ID, tiêu đề, phiên bản, ngày, chủ, ai được xem.

**Bẫy thường gặp:** cắt ngang bảng hoặc code; đoạn không có ID; nhồi hàng chục đoạn vào prompt; chỉ đo kết quả cuối; bộ chấm không
được xem nguồn. Câu trả lời không thể tốt hơn những gì tìm được, nên sửa khâu tìm trước khi sửa prompt.

### DoD

| Mục | Yêu cầu | Chuẩn bị hoặc làm | Bằng chứng | Ticket |
|---|---|---|---|---|
| G9.1 | Nêu khái niệm R01 và R02 | R01: trả lời dựa trên nguồn. R02: đánh giá RAG | Trả lời miệng | – |
| G9.2 | Định nghĩa RAG là quá trình, cách đánh giá | Tập nói trong 1 phút | Trả lời miệng | – |
| G9.3 | Khi nào cần RAG, classic hay agentic | Gmail và Calendar gọi API trực tiếp; RAG cho tài liệu dự án giả | Đoạn trong ADR | CDL-30 |
| G9.4 | Trình bày case study R01 và R02, vai trò truy xuất và trích nguồn | R01: trợ lý cho người mới. R02: từ chối khi chính sách không có | Trả lời miệng, 3 câu trả lời có nguồn | CDL-30 |
| G9.5 | Prompt RAG đủ id, tiêu đề, ngày, trích trước, câu không tìm thấy, ưu tiên mới nhất; nội dung truy xuất nằm ở lượt user | Tài liệu giả có hai phiên bản mâu thuẫn | Prompt, test mâu thuẫn, test không có đáp án | CDL-30 |
| G9.6 | Chọn long context hay truy xuất có lý do; agentic RAG có luật dừng | Nêu cỡ kho, độ trễ, bề mặt injection | ADR, test luật dừng | CDL-30 |

> Từ 23/12/2026, [ADR 0008](adr/0008-small-document-rag.md) thay ADR 0005 và constitution 2.1.0 cho phép một bản RAG nhỏ.

---

## Artifact theo checkpoint

Roadmap ghi cho mỗi checkpoint một "artifact required", tức thứ người review sẽ muốn mở ra xem. **DoD vẫn là thước chấm**; bảng này
giúp bạn không thiếu bằng chứng. ⚠ là phần **chưa ghi rõ trong tiêu chí ticket** (đối chiếu với backlog ngày 24/12).

| Mã | Artifact roadmap yêu cầu | Ticket | Còn thiếu trong ticket |
|---|---|---|---|
| P01 | Prompt mẫu, output đã kiểm | CDL-12 | |
| P02 | Bộ ví dụ, bảng so sánh | CDL-34 | |
| P03 | Bảng ca tấn công, ghi chú cách sửa | CDL-20, 25 | |
| S01 | `SKILL.md`, trace gọi skill | CDL-13 | |
| S03 | Kết quả test, người khác review | CDL-32, 33 | |
| S04 | ≥10 câu nên, ≥10 câu không nên; ma trận nhầm lẫn; mô tả trước và sau khi sửa | CDL-33 | ⚠ Ma trận nhầm lẫn, hai bản mô tả |
| S05 | Bảng quyền, cấu hình sandbox, biên bản review script, một trace bị từ chối | CDL-32 | ⚠ Sandbox, trace bị từ chối |
| S06 | Checklist, script kiểm, hai trace: đạt và chạm trần | CDL-32 | ⚠ Trace chạm trần |
| S07 | Sổ đăng ký skill (chủ, phiên bản, phạm vi, quyền), báo cáo phát hành, changelog | CDL-33 | ⚠ Phạm vi và quyền trong sổ |
| T01 | Schema, log gọi tool | CDL-11 | |
| T02 | Cấu hình MCP, trace giao thức | CDL-11 | |
| T03 | Threat model, log từ chối | CDL-17 | |
| A01 | Repo, trace chạy | CDL-15 | |
| A02 | Mô hình trạng thái, trace khôi phục | CDL-31 | |
| A03 | Báo cáo đánh giá, log phê duyệt | CDL-20, 24, 34 | |
| A04 | Cấu hình harness, danh sách tool có **mức rủi ro**, trace có bước xin duyệt | CDL-15, 24 | ⚠ Mức rủi ro từng tool |
| A05 | Ngân sách ngữ cảnh, một bản tóm tắt sau nén, file tiến độ, trace chạy tiếp | CDL-31 | ⚠ Bản tóm tắt sau nén |
| A06 | Cấu hình hook, chính sách quyền, log từ chối, log duyệt một hành động không hoàn tác | CDL-17, 24 | |
| A07 | Định nghĩa subagent, bản giao việc, tóm tắt trả về, token có và không có subagent | CDL-21 | ⚠ So sánh token |
| A08 | Cấu trúc trace, bảng lỗi có số lần, một phân tích nguyên nhân gốc gắn với ca test | CDL-25 | |
| M01 | Log phiên, bảng việc, lịch sử branch | CDL-36 | |
| M02 | Bản giao việc, output worker | CDL-21, 22 | |
| M03 | Nhật ký mâu thuẫn, test tích hợp | CDL-23, 36 | |
| O01 | Kiến trúc, trace của điều phối viên | CDL-14, 23 | ⚠ Trace của điều phối viên |
| O02 | Cấu hình, trace khi lỗi | CDL-15, 25 | |
| O03 | Rubric, trace trước và sau | CDL-32 | |
| W01 | Sơ đồ workflow, log test | CDL-16 | ⚠ Sơ đồ workflow |
| W02 | Trace, báo cáo so sánh | CDL-22, 32 | |
| W03 | Repo, kiến trúc, bằng chứng triển khai, góp ý sau demo | CDL-27, 28, 35 | ⚠ Góp ý sau demo |
| H01 | Sơ đồ harness có nhãn, cấu hình, một trace đầy đủ | CDL-15 | |
| H02 | Thư mục skill, log tìm → nạp → chạy script, danh sách tool skill cần | CDL-13, 32 | ⚠ Danh sách tool skill cần |
| R01 | Danh mục tài liệu, trace có trích nguồn | CDL-30 | ⚠ Danh mục tài liệu |
| R02 | Bộ câu hỏi, báo cáo đánh giá | CDL-30 | |

---

## Mock Project và Demo

**Ba checkpoint**
1. **Chốt đề bài**, hạn 24/12: ai dùng, đau ở đâu, input → AI → output, dữ liệu và tool, chỗ dùng của cả 4 nhóm nội dung, thước đo có số.
2. **Chạy được trên máy local:** README chạy được từ đầu, video ngắn, có giới hạn vòng lặp, thử lại và quyền.
3. **Demo & Interview 1:1**, 15/01: demo trực tiếp, giải thích vì sao thiết kế như vậy và giới hạn của nó.

**Kịch bản demo nên có**
- Một lần thành công có trích nguồn.
- Một nguồn lỗi, kết quả `PARTIAL`.
- Một email chứa injection bị vô hiệu.
- Một hành động ghi phải chờ duyệt, và một hành động bị `DENY`.
- Một trace với lý do dừng, token và chi phí.
- Bảng so sánh phương án đơn giản với multi-agent.

**Câu hỏi phỏng vấn nên luyện**
1. Vì sao chỗ này là workflow mà không phải agent?
2. Nếu bỏ prompt bảo vệ, lớp nào vẫn chặn được?
3. Multi-agent hơn bao nhiêu, tốn thêm bao nhiêu, có đáng không?
4. Tiến trình tắt giữa lúc tạo bản nháp thì chuyện gì xảy ra?
5. Làm sao biết bộ chấm đáng tin?
6. Điểm yếu lớn nhất hiện nay là gì, và bạn sẽ sửa thế nào?

## Thứ tự làm

Cả 64 mục DoD đã có ticket, trừ các mục chỉ cần trả lời miệng (G8.3, G8.4, G9.1, G9.2). Có ticket **chưa phải là đạt**:
mỗi mục vẫn cần bằng chứng và mentor xác nhận.

| Sprint | Ngày | Việc chính | Ticket |
|---|---|---|---|
| S1 | 24/12–27/12 | Đề bài, slide G1, prompt v1, skill, router, bộ đánh giá có holdout | CDL-40, 12, 13, 14, 20 |
| S2 | 28/12–01/01 | Gmail, Calendar, MCP, harness, daily brief, quyền, trích nguồn, skill thứ hai | CDL-9, 10, 11, 15–19, 33 |
| S3 | 02/01–06/01 | Lưu và chạy tiếp, duyệt nháp, email → sự kiện lịch, bộ nhớ, multi-agent, bộ chấm | CDL-31, 24, 29, 37, 21–23, 32 |
| S4 | 07/01–10/01 | RAG, phiên song song, nút tắt và chi phí, giao diện, gây lỗi, đo thêm | CDL-30, 36, 35, 26, 27, 25, 34 |
| S5 | 11/01–12/01 | Tải tài liệu lên, chấm tay, đánh giá cuối | CDL-39, 38, 28 |
| – | 13/01–14/01 | Để trống: sửa lỗi, tập demo | |

- **CDL-38:** chấm tay dần từ 07/01, không để dồn đến ngày cuối.
- **Nếu trễ, bỏ theo thứ tự:** CDL-39, lịch chạy 08:00 (một phần CDL-27), CDL-29. Không mục DoD nào bắt buộc ba phần này.

## Điểm chưa rõ, cần hỏi mentor

1. Thang điểm từ 70 đến 100 chia thế nào? "Một phần" được tính ra sao?
2. Ngày thi D1–D15 ứng với ngày nào trên lịch?
3. Ngưỡng do team đặt là bao nhiêu: trigger precision và recall, độ chính xác chọn tool, mức pass^k?
4. S02 và W04 nằm trong DoD nhưng không có bài hướng dẫn. Cần nộp gì, và `SKILL.md` tối đa bao nhiêu?
5. OpenRouter có được coi là "stack được duyệt" và "license cá nhân" không?
6. Harness tự viết bằng Java có được chấp nhận cho mục yêu cầu cấu hình "harness có sẵn" (H01) không, hay phải dùng thêm cấu hình Claude Code?

**Chỗ tài liệu nguồn thiếu hoặc không khớp nhau**
- File roadmap v1.1 có link tới phần "L2c Technical Baseline (3)" nhưng không có nội dung. S02 và W04 chỉ xuất hiện trong checklist, không có thẻ mô tả.
- File roadmap ghi hai thứ tự nâng bậc. Phần kiến trúc: prompt → agent → multi-agent → orchestrator. Phần gateway: một lời gọi → workflow → agent → multi-agent. Theo phần gateway, vì khớp với constitution.
- Thẻ T01 trong file roadmap cũng liệt kê `any` và ép tên tool. Vẫn theo DoD: chỉ `auto` hoặc `none`.
- DoD dẫn tới AG 04, 05, 13 và 18 nhưng thư viện không có trang riêng cho bốn mục này. Chỉ có đoạn tóm tắt ngắn cho từng mục trong sơ đồ ở trang tổng quan AI Agents; phần tương ứng ở trên dựa vào đó.
- Trang Agents 12 cho bộ chấm tối đa 4 vòng; DoD (G4.12) và trang module ghi 3. Theo mức 3.
- Trang Agents 03 liệt kê `any` và ép tên tool; DoD và trang Prompt 11 nói model Claude mới từ chối kiểu này. Theo DoD.
- Trang RAG 15 khuyên temperature 0–0,3; trang Prompt 10 nói model Claude mới không nhận temperature. Kiểm tra model đang dùng.
- Theo trang Prompt 12, citations có sẵn của API không dùng chung được với structured output. Dự án cần JSON, nên dùng ID bằng chứng và tự kiểm bằng code.
- Các con số trong case study của thư viện là ví dụ minh hoạ. Khi báo cáo, chỉ dùng số tự đo.
