# Changelog

Mỗi lần hoàn thành một việc (M-x, sửa thiết kế, cập nhật tài liệu) ghi ở đây kèm ngày và nội dung ngắn gọn. TheoCLAUDE.md, tài liệu `.md` mới/đã sửa phải thêm vào index `docs/README.md` (nếu là file mới).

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
