# Changelog

Mỗi lần hoàn thành một việc (M-x, sửa thiết kế, cập nhật tài liệu) ghi ở đây kèm ngày và nội dung ngắn gọn. TheoCLAUDE.md, tài liệu `.md` mới/đã sửa phải thêm vào index `docs/README.md` (nếu là file mới).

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

...

## M30 — Đổi trạng thái ứng tuyển (UC-07, FR-26)

...

## M31 — Thông báo email + trong hệ thống khi đổi trạng thái (FR-26)

...
