# Changelog

Mỗi lần hoàn thành một việc (M-x, sửa thiết kế, cập nhật tài liệu) ghi ở đây kèm ngày và nội dung ngắn gọn. TheoCLAUDE.md, tài liệu `.md` mới/đã sửa phải thêm vào index `docs/README.md` (nếu là file mới).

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
