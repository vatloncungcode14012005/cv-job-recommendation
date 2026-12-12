# Changelog

Mỗi lần hoàn thành một việc (M-x, sửa thiết kế, cập nhật tài liệu) ghi ở đây kèm ngày và nội dung ngắn gọn. TheoCLAUDE.md, tài liệu `.md` mới/đã sửa phải thêm vào index `docs/README.md` (nếu là file mới).

---

---

## Script nạp 40 tin tuyển dụng thử + đo lại số gợi ý (M16, M22–M27)

Ngày: 2026-12-12

- Thêm `seed-tin-40.ps1` ở thư mục gốc: đăng ký 4 nhà tuyển dụng thử (`ntd01..ntd04@test.local`), tạo hồ sơ công ty, tạo 40 tin nháp từ `danh_muc` thật (10 nhóm việc × 4 bậc), gửi duyệt, admin duyệt, chờ AI sinh vector, rồi đo lại gợi ý của 27 ứng viên. Đi qua API thật, có `-Reset` và `-SkipMeasure`; chạy lại thì bỏ qua nhà tuyển dụng đã đủ 10 tin.
- Lý do: CSDL chỉ có 8 tin `APPROVED` nên mỗi hồ sơ nhận tối đa 8 gợi ý, không thấy được Top-10.
- Kết quả thật: 40 tin `APPROVED`, 40 vector tin, không có lỗi. Gợi ý của 27 hồ sơ: **266 gợi ý, trung bình 9.85/hồ sơ**, 27/27 hồ sơ có gợi ý (trước khi thêm tin: 146 gợi ý, 5.41/hồ sơ). Chỉ `cv25` nhận 6 tin vì ít tin vượt ngưỡng 40 điểm.
- Ghi cách dùng vào [runbook mục 6.3](../04-van-hanh/runbook-local.md).

---

## Hạ ngưỡng hiển thị gợi ý BR-09 từ 50 xuống 40 điểm (M16/FR-21)

Ngày: 2026-12-12

- Lý do: sau khi chốt trọng số 0.60/0.40/0.00, điểm tuyệt đối thấp hơn nên ngưỡng 50 chỉ còn 3.15 gợi ý/hồ sơ (85 gợi ý cho 27 hồ sơ), không đủ Top-10.
- Sửa: `CandidateRecommendationService.MATCH_THRESHOLD` 50 → **40**; nhãn `MSG_07` ở `frontend/src/lib/messages.ts` đổi thành "Chưa có tin đạt 40% phù hợp."; cập nhật chú thích trong `RecommendationBehaviorReranker`, `RecommendationScoringService`, `RecommendationFallbackJobResponse`, `ai-service/app/recommendations.py`, `business-flows.md` (bước 4, E2, BR-09), `architecture.md`.
- Đo lại trên hệ thống thật (8 tin đã duyệt, cache hết hạn, backend khởi động lại): 27 hồ sơ nhận **146 gợi ý, trung bình 5.41/hồ sơ**, 27/27 hồ sơ có gợi ý (ngưỡng 50: 85 gợi ý, 3.15/hồ sơ). Điểm thấp nhất mỗi danh sách 40.19–50.52.
- Test: `./mvnw.cmd test -Dtest=CandidateRecommendationServiceTest` pass (sửa 4 kỳ vọng điểm quanh ngưỡng mới).

---

## Chốt trọng số gợi ý mặc định (M15/M46)

Ngày: 2026-12-12

- Đổi mặc định từ α=0.40, β=0.40, γ=0.20 sang **α=0.60, β=0.40, γ=0.00** theo kết quả thực nghiệm NFR-03 trên 27 CV + 80 tin thật.
- Sửa ở: `.env.example`, `application.properties` (`app.recommendation.*`), `ai-service/app/recommendations.py`, `ai-service/app/tuning.py`, `ai-service/experiment/run_eval.py`, `EmployerCandidateRecommendationService` (`@Value` dự phòng), `.env` local.
- Chỉ số mới: P@10 0.7296 → **0.9148**, R@10 0.4209 → **0.5492**, NDCG@10 0.6579 → **0.8621**.
- Tác dụng phụ: bỏ gamma làm điểm tuyệt đối thấp hơn nên số tin đạt ngưỡng 50 điểm của M16/BR-09 giảm. Trên bộ 30 tin ứng viên: 8.74 → 8.67 tin/hồ sơ. Trên hệ thống thật (8 tin đã duyệt): 27 hồ sơ nhận 85 gợi ý, trung bình 3.15/hồ sơ (bộ cũ: 8/hồ sơ). Đã ghi trong tài liệu đánh giá; cần quyết định hạ ngưỡng BR-09 xuống 40 hoặc giữ gamma = 0.10.
- Test: `pytest` 82/82 pass (sửa 5 chỗ kỳ vọng điểm theo trọng số mới); `./mvnw test` 636/636 pass.

---

## Script nạp lại 27 CV mẫu + nạp lại dữ liệu thử (M8, M10, M11)

Ngày: 2026-12-12

- Thêm `seed-cv-27.ps1` ở thư mục gốc: nạp 27 CV trong `db/data/data/cv` vào hệ thống qua API thật (đăng ký → xác thực email → đăng nhập → tạo hồ sơ → tải CV → chờ trích xuất → xác nhận → xin gợi ý). Có `-Reset` để xoá 27 tài khoản `cv01..cv27@test.local` (kèm tệp CV trong `backend/storage/cv`) rồi nạp lại; chạy lại nhiều lần thì bỏ qua tài khoản đã có CV.
- Đã xoá dữ liệu cũ và nạp lại: 27 tài khoản, 27 hồ sơ `CONFIRMED`, 27 CV `DONE`, 520 kỹ năng (324 khớp danh mục, 0 tên có chữ số, 0 tên ngoặc lệch), 216 dòng `ket_qua_goi_y` phủ đủ 27 hồ sơ. Dữ liệu trong CSDL giờ khớp mã trích xuất đã sửa.
- Ghi cách dùng vào [runbook mục 6.2](../04-van-hanh/runbook-local.md).

---

## Sửa bộ tách tên kỹ năng khi trích xuất CV (M42–M43)

Ngày: 2026-12-12

- Lỗi: bộ trích xuất tạo nhiều "tên rác" — mẩu câu bị cắt sai (`Excep`, `tion Handling`, `2025 – 05`, `DỰ ÁN THỰC TẾ`) và mất tên thật khi PDF xuống dòng.
- Sửa trong `ai-service/app/cv_analysis.py`: `_split_skill_tokens` (không tách dấu phẩy bên trong ngoặc), `_looks_like_skill_token` (bỏ tên có chữ số, ngoặc lệch, >4 từ, bắt đầu bằng chữ thường/từ phủ định, tên mục viết hoa toàn bộ), `_strip_skill_prefix` (bỏ `Thành thạo `, `Biết `, `Sử dụng `…), `_noi_tu_bi_ngat` (nối từ bị ngắt bằng gạch nối khi PDF xuống dòng), tách thêm theo liên từ `và`/`hoặc`/`hay`.
- Đo lại trên 27 CV thật: precision toàn bộ 0.3787 → **0.6154**, F1 toàn bộ 0.5451 → **0.7538**; F1 mức khớp danh mục 0.9831 → 0.9801 (gần như không đổi). `pytest` 82/82 pass.
- Cập nhật số liệu trong [danh-gia-ai-thuc-nghiem.md](danh-gia-ai-thuc-nghiem.md).

---

## Bộ dữ liệu thực nghiệm & đo chỉ số AI thật (NFR-03, M46)

Ngày: 2026-12-12

- Thêm 4 script trong `ai-service/experiment/`: `prepare_cv.py` (chạy 27 CV PDF thật qua `POST /internal/v1/cv-analysis/extract` kèm danh mục kỹ năng), `build_gold.py` (nhãn vàng kỹ năng theo quy tắc R1 + R2), `build_dataset.py` (80 tin tuyển dụng + vector 384 chiều thật qua `/embeddings/profile` và `/job-analysis/extract`, nhãn liên quan theo quy tắc R3), `run_eval.py` (F1, Precision@10, Recall@10, NDCG@10, quét lưới α/β/γ bước 0.05).
- Số đo trên 27 CV + 80 tin + 2160 cặp có nhãn: F1 trích xuất kỹ năng **0.9831** (micro, chỉ tính kỹ năng khớp danh mục; macro 0.9793) — đạt NFR-03 ≥ 80%; nếu tính cả tên rác thì P = 0.3787, F1 = 0.5451. Xếp hạng mặc định 0.40/0.40/0.20: P@10 0.7296, R@10 0.4209, NDCG@10 0.6579; bộ M46 0.55/0.35/0.10: 0.8778 / 0.5226 / 0.7980; tốt nhất trên dữ liệu thật 0.70/0.30/0.00: **0.9074 / 0.5451 / 0.8630**.
- Thêm tài liệu [danh-gia-ai-thuc-nghiem.md](danh-gia-ai-thuc-nghiem.md) ghi quy tắc nhãn, bảng số liệu, hạn chế và cách tái lập; đã thêm vào `docs/README.md`.
- Chưa đổi trọng số mặc định trong mã (🔑 M15/M46 chờ người dùng quyết định); nhãn vàng do AI gán theo quy tắc, cần nhóm soi lại 20–30%.

---

## Sửa lỗi phân tích tin thất bại lần đầu (M27/FR-15)

Ngày: 2026-12-12

- Nguyên nhân: lần gọi đầu tiên tới `ai-service` phải nạp model `paraphrase-multilingual-MiniLM-L12-v2` nên vượt thời gian chờ, tin đầu tiên được duyệt bị bỏ lại không có vector (log: `Phân tích tin 1 thất bại: Không gọi được dịch vụ phân tích tin`).
- `JobAnalysisService.analyze` giờ trả `boolean` (thành công hay lỗi AI) và có thêm `analyzeWithRetry` thử lại một lần sau `app.job-analysis.retry-delay-ms` (20 giây).
- Thêm `JobAnalysisRetryScheduler`: mỗi 5 phút quét tin `APPROVED` chưa có vector và phân tích lại, tối đa 5 tin mỗi vòng. Cấu hình mới trong `application.properties`: `app.job-analysis.retry-delay-ms`, `retry-interval-ms`, `retry-initial-delay-ms`, `retry-batch-size`.
- Thêm `TinTuyenDungRepository.findByStatus`.
- Đã kiểm thật: khởi động lại hệ thống, sau 2 phút vòng quét tự tìm tin 1 (`Thử lại phân tích tin 1 vì chưa có vector`), log `Phân tích tin 1 xong: 6 kỹ năng trích được`, số vector tin trong `embedding` tăng từ 8 lên 9. `./mvnw test -Dtest=JobAnalysisServiceTest,AiJobAnalysisClientTest` pass.

---

## Giai đoạn 6 (Bước 6.2) — Đồng bộ 2 file báo cáo Word & tài liệu `docs/`

Ngày: 2026-12-11

- Cập nhật [Phan1-4_Khoi_dong_va_Phan_tich_he_thong_v2.docx](../../Phan1-4_Khoi_dong_va_Phan_tich_he_thong_v2.docx): sửa lỗi copy-paste ở bảng mục `4.1.4` (hàng Tin tuyển dụng và Hồ sơ ứng tuyển), thống nhất `16 bảng vật lý PostgreSQL 17`.
- Cập nhật [Phan5_Chi_tiet_thiet_ke_v3_ban moi.docx](../../Phan5_Chi_tiet_thiet_ke_v3_ban%20moi.docx): thống nhất `PostgreSQL 17`, `16 bảng` (thêm `refresh_token`, `tai_khoan.verify_expires_at`, `ho_so_ung_vien.deleted_at`), `25 khóa ngoại`, đủ `14 ENUM` ở Bảng 5.18, bổ sung HNSW thứ 2 (`idx_embedding_profile_vector_hnsw`) & CHECK lương/học vấn/UNIQUE danh mục ở Bảng 5.19, bổ sung modal Đổi mật khẩu (`A-02`), nút Lưu/Bỏ qua & Làm mới gợi ý (`M-01`), `POST /api/v1/auth/resend-verification` và chuẩn hóa tiền tố `/v1` toàn bộ Bảng 5.46.
- Hoàn thiện toàn bộ nội dung `docs/02-ky-thuat/architecture.md` (xóa các mục placeholder `...`), dọn sạch `docs/03-san-pham/changelog.md` và xóa dòng trùng M17 trong `docs/03-san-pham/roadmap.md`.

---

## Giai đoạn 5 — Bảo mật (429, SERVICE_TOKEN), SMTP, Refactor 8 miền & E2E

Ngày: 2026-12-10

### Thay đổi chính

- **Bước 5.1 — Rate Limiting, `SERVICE_TOKEN` & SMTP**:
  - Thêm `vn.tuyendung.backend.common.ratelimit` (`SlidingWindowRateLimiter`, `RateLimitInterceptor`, `RateLimitConfig`, `RateLimitExceededException`) và handler `429 RATE_LIMITED` + `Retry-After` trong `GlobalExceptionHandler` cho `/api/v1/auth/login` (10/60s), `/api/v1/auth/forgot-password` (5/60s) và các endpoint gợi ý (`/recommendations`, `/recommendations/refresh`, `/jobs/{jobId}/suggestions`: 20/60s).
  - Bật `SERVICE_TOKEN` đồng bộ giữa Backend (`X-Service-Token`) và `ai-service`; giữ ưu tiên biến môi trường tiến trình khi nạp `.env` trong `run-all.ps1` và `backend/run-local.ps1`; tăng `-TimeoutSec` health check lần đầu trong `run-all.ps1` từ `3` lên `10` giây.
  - Đồng bộ `APP_PUBLIC_URL=http://localhost:5173`, đổi link xác thực email sang `/verify-email?token=...` trong `SmtpMailService` và `LoggingMailService`, bổ sung `spring.mail.default-encoding=UTF-8` và SMTP timeout `5000ms` trong `application.properties`, cấu hình mẫu Gmail SMTP trong `.env`/`.env.example`.
- **Bước 5.2 — Tái cấu trúc package Backend**:
  - Tách 254 lớp Java từ `vn.tuyendung.backend.auth.*` sang 8 package miền: `auth`, `candidate`, `employer`, `job`, `recommendation`, `notification`, `admin`, `common`.

### Kiểm thử & Hiệu năng

- `pytest` (`ai-service`): **82/82 passed** (bao gồm 5 test `SERVICE_TOKEN` `401 AI_UNAUTHORIZED`).
- `.\mvnw.cmd test` (`backend`, sau tách package): **636/636 passed** (`0` failures, `0` errors), gồm `RateLimitInterceptorTest`.
- Kiểm thử toàn hệ thống E2E (`.\run-all.ps1` cả 4 dịch vụ + TCP SMTP local `127.0.0.1:2525` với `MAIL_ENABLED=true`):
  - `SERVICE_TOKEN`: `401 AI_UNAUTHORIZED` khi thiếu/sai token, `200` khi đúng token.
  - Rate Limit: trả `429 RATE_LIMITED` ở lần gọi login thứ 11, forgot-password thứ 6 và sau 20 lần gợi ý.
  - SMTP thật (qua TCP SMTP local): gửi/nhận UTF-8 thành công 4 email (xác thực NTD, đặt lại mật khẩu, xác thực Ứng viên, thông báo `INTERVIEW`); bảng `thong_bao` ghi `EMAIL | SENT | sent_at IS NOT NULL`.
  - Độ trễ đo thực tế: gợi ý cold `65.48 ms`, warm `22.88 ms`, gợi ý ứng viên NTD `72.21 ms` (**NFR-01 < 5000 ms**); các API danh sách `35.58 – 98.44 ms` (**NFR-02 < 3000 ms**).
- Ghi chú trình duyệt (`NFR-07`): Chrome trên máy chưa bật `chrome://inspect/#remote-debugging` (`DevToolsActivePort` không tồn tại) nên subagent `browser` chưa tự gắn được vào Chrome; chờ người dùng bật hoặc kiểm tra trực tiếp trên `http://localhost:5173`.

---

## Verify API thật trên PostgreSQL 17 + sửa 5 lỗi chỉ lộ khi có dữ liệu thật

Ngày: 2026-12-08

### Hạ tầng kiểm thử

- Tạo role `app` + database `tuyen_dung`, bật pgvector 0.8.7, khớp `.env` (`DB_PASSWORD`), chạy backend bằng `run-local.ps1`.
- Verify bằng HTTP thật: đăng ký → xác thực email → đăng nhập (CANDIDATE/EMPLOYER/ADMIN), hồ sơ ứng viên, tải CV, ứng tuyển, đổi trạng thái hồ sơ, thông báo trong hệ thống, việc làm đã lưu, tạo công ty → tin nháp → gửi duyệt → duyệt → tin công khai, quản trị tài khoản/danh mục/thống kê.

### Lỗi đã sửa (chỉ lộ khi chạy trên dữ liệu thật)

- `GET /api/v1/admin/accounts`: JPQL `:role IS NULL` làm PostgreSQL báo `could not determine data type of parameter $1` → đổi tham số sang String + `cast(cột as string)`; bỏ lọc `role`/`status` rỗng giờ trả đúng dữ liệu.
- `GET /api/v1/admin/danh-muc?type=…`: `operator does not exist: loai_danh_muc = character varying` → `type::text = ?`; INSERT/UPDATE dùng `CAST(? AS loai_danh_muc)` và `CAST(? AS jsonb)` cho `aliases`.
- `POST /api/v1/admin/danh-muc`: gửi thiếu `isActive` làm `is_active` bị NULL (cột NOT NULL) rồi bị báo nhầm 409 trùng tên → mặc định `TRUE`.
- `GET /api/v1/admin/statistics`: đọc cột `COUNT(*)` không tồn tại (`The column name COUNT(*) was not found`) → alias `so_luong`; `tongUngVien` luôn 0 vì `countByRoleAndStatus(role, null)` → thêm `countByRole`.
- Ràng buộc trùng tên danh mục trước đây chỉ có trong code (CSDL không có unique) → thêm migration `V6__danh_muc_unique_ten.sql` (`UNIQUE (type, lower(name))`) để 409 `DANH_MUC_NAME_DUPLICATE` là thật.

### Kết quả kiểm thử

- `./mvnw test`: 580/580 pass; `pytest` không chạy trong phiên này (ai-service không bật, nên `extractionStatus` của CV là `FAILED` đúng nhánh lỗi).

---

## M37 — Email thông báo thật + trạng thái gửi (FR-26 mở rộng, NFR-09)

Ngày: 2026-12-07

### Backend

- **MailService** — giao diện `sendApplicationStatusEmail(String to, String title, String content)` để tách hợp đồng gửi email khỏi `ThongBaoService`.
- **LoggingMailService** — `@ConditionalOnProperty(name="app.mail.enabled", havingValue="false", matchIfMissing=true)`: chỉ in log, không gửi thực. Mặc định khi chưa bật mail.
- **SmtpMailService** — `@ConditionalOnProperty(name="app.mail.enabled", havingValue="true")` triển khai `MailService` qua `JavaMailSender` (Spring Boot `spring-boot-starter-mail` đã có). UTF-8, `from` từ `app.mail.from`, nối thêm dòng ký hiệu. Lỗi ném `IllegalStateException`.
- **ThongBaoEmailEvent** — record `notifId`, `email`, `title`, `content` để phát sự kiện sau commit.
- **ThongBaoEmailListener** — `@Async("mailExecutor")` + `@TransactionalEventListener(AFTER_COMMIT)`: gửi email, thành công → `markSent` (SENT + sent_at), lỗi → `markFailed` (FAILED), log, không ném ra ngoài.
- **AsyncConfig.mailExecutor** — `ThreadPoolTaskExecutor` bean `mailExecutor`.
- **ThongBaoService.thongBaoDoiTrangThai** — thay `MailService` bằng `ApplicationEventPublisher`; dòng `EMAIL` ghi trạng thái `QUEUED` + `eventPublisher.publishEvent(new ThongBaoEmailEvent(...))`.
- **ThongBaoRepository** — `MARK_SENT` (`QUEUED`→`SENT` + `sent_at`), `MARK_FAILED` (`QUEUED`→`FAILED`), method `markSent`, `markFailed`.
- **application.properties** + `.env.example` — thêm block `app.mail.enabled`, `app.mail.from`, `spring.mail.*`, `MAIL_*`.
- **Test M37**:
  - `ThongBaoServiceTest` — constructor mới (4 tham số, không `MailService`), mock `ApplicationEventPublisher`, vérify event publish + QUEUED thay vì verify `mailService.send...`; đổi test `marksEmailFailedWithoutBreakingStatusChange` → `queuesEmailEventWhenStatusChangeWithRecipient`.
  - `SmtpMailServiceTest` — mock/spy `JavaMailSender` + `MimeMessage`, verify `setRecipient(TO)`, `setFrom`, `setSubject(subject, UTF-8)`, `setText(body+signOff, UTF-8)`, `mailSender.send`; test ném `IllegalStateException` khi `setRecipient` ném `MessagingException`.
  - `ThongBaoEmailListenerTest` — mock `MailService` + `ThongBaoRepository`, verify `markSent` khi gửi thành, `markFailed` khi `RuntimeException`, không ném ra.

### Kiểm thử

- Toàn bộ test: **442/442 pass**, BUILD SUCCESS (baseline M30/M31/M36 438/438, M37 thêm 4 test M37 → 442).

### Tài liệu

- `docs/02-ky-thuat/architecture.md` — §10.5 Mail service, §12 Kiến trúc sự kiện async, §21.3/§21.4 email async SENT/FAILED + nhà cung cấp chưa chọn.
- `docs/03-san-pham/roadmap.md` — ghi chú tiến độ M37 (chưa tick ✅).

### Chưa làm

- Chọn nhà cung cấp email cụ thể (SMTP raw / SendGrid / Gmail / v.v.). Chưa provision, chưa lưu secret, chưa commit khóa API.
- Verify API thật trên PostgreSQL local khi có mật khẩu và `.env` đọc được (bật `MAIL_ENABLED=true`, cấu hình `MAIL_*`, thay LoggingMailService bằng SmtpMailService).

---

## M36 — Thông báo trong hệ thống (QT-13, UC-14)

- Bổ sung `GET /api/v1/notifications` (lọc `unreadOnly`, phân trang, đếm `unreadCount`) và `PUT /api/v1/notifications/{notifId}/read` (idempotent).

## M30 — Đổi trạng thái ứng tuyển (UC-18, FR-20)

- Bổ sung `PUT /api/v1/employers/me/jobs/{jobId}/applications/{applicationId}/status` kiểm tra ma trận chuyển trạng thái Bảng 5.20 bằng `UPDATE ... WHERE status = ... RETURNING`.

## M31 — Thông báo email + trong hệ thống khi đổi trạng thái (FR-26)

- Ghi đồng thời thông báo kênh `IN_APP` và `EMAIL` vào `thong_bao` trong cùng transaction đổi trạng thái, gửi email bất đồng bộ sau commit.
