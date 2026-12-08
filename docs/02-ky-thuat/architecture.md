# Kiến trúc hệ thống (continuous draft)

Chế độ làm việc song song của nhóm: nhóm tạo tài liệu, AI triển khai theo roadmap. Tài liệu này theo dõi kiến trúc Realm B (Backend + Dịch vụ AI) và một phần Realm A (Frontend + UX) khi có thay đổi. Mỗi thay đổi kiến trúc đều ghi ở đây và trong `docs/03-san-pham/changelog.md`.

---

## 1. Tổng quan sản phẩm

...

## 2. Phạm vi sản phẩm

...

## 3. Mục tiêu sản phẩm

...

## 4. Các vai trò hệ thống

...

## 5. Kiến trúc tổng thể

### 5.1 Cấu trúc microservices

...

### 5.2 Lớp của từng service

...

## 6. Kiến trúc dữ liệu

...

## 7. Thiết kế giao diện (UX)

...

## 8. Chứng thực & Phân quyền

...

## 9. Phân loại yêu cầu chất lượng

...

## 10. Triển khai Backend — Realm B

### 10.1 Kiến trúc lõi (đã triển khai)

...

### 10.2 Lệnh đổi trạng thái ứng tuyển (M30 / FR-26)

...
- `PATCH /api/v1/employers/me/jobs/{jobId}/applications/{applicationId}/status` — `UngTuyenNhaTuyenDungController` → `UngTuyenNhaTuyenDungService.capNhatTrangThai` → `HoSoUngTuyenRepository.UPDATE_STATUS` (RETURNING) chống race 409 `UNG_TUYEN_INVALID_STATUS`; trigger `trg_ho_so_ung_tuyen_trang_thai` cập nhật `updated_at` bảng `ho_so_ung_tuyen`.

### 10.3 Thông báo trong hệ thống (M36 / M-06 / QT-13)

...
- `ThongBaoService.list` / `markRead` — đọc danh sách `IN_APP` + đếm chưa đọc; `ThongBaoController` (GET list + PUT read); trang nhận diện (unread, unreadCount).
- `ThongBaoRepository` — `SELECT_IN_APP`, `COUNT_IN_APP`, `COUNT_UNREAD`, `MARK_READ` (COALESCE idempotent, điều kiện `account_id` 404).

### 10.4 Thông báo email + trạng thái gửi (M31 + M37 / FR-26, NFR-09)

...

### 10.5 Mail service (M31 + M37) — Spring Mail, không phụ thuộc vendor

- `MailService` (giao diện, `vn.tuyendung.backend.auth.service.MailService`): phương thức `sendApplicationStatusEmail(String to, String title, String content)` — hợp đồng gửi email thông báo thay đổi trạng thái ứng tuyển.
- `LoggingMailService` — `@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)`: chỉ in log, không gửi thực. Mặc định khi `app.mail.enabled` chưa bật, dùng để development/test không phụ thuộc SMTP.
- `SmtpMailService` — `@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")`: triển khai `MailService` qua `JavaMailSender` (Spring Boot starter `spring-boot-starter-mail` đã có trong `pom.xml`). Gửi UTF-8, `From` lấy từ `app.mail.from`, nội dung nối thêm dòng ký hiệu "Trân trọng, Website tuyển dụng gợi ý việc làm". Lỗi cấu hình/gửi ném `IllegalStateException` — nơi gọi (listener) ghi nhận.
- Cấu hình: `application.properties` (và `.env.example`) chứa `app.mail.enabled`, `app.mail.from`, `spring.mail.host/port/username/password/properties.smtp/auth/starttls`.
- Không dùng provider cụ thể trong code; khi có mật khẩu SMTP thực, bật `MAIL_ENABLED=true` và cấu hình `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS` trong `.env` để `SmtpMailService` thay `LoggingMailService`.

### 10.6 Service gợi ý việc làm (M-02, M-05 — xác nhận)

- Re-ranking nhẹ theo hành vi: `RecommendationBehaviorReranker` chạy sau `RecommendationScoringService` trên Top-10 đạt ngưỡng ≥50, đọc sự kiện `phan_hoi` gần nhất (cửa sổ `app.recommendation.behavior-window-days`, mặc định 30 ngày) qua `PhanHoiRepository.findLatestActions`, cộng/trừ điểm (APPLY +10, SAVE +8, VIEW +2, SKIP −8), loại tin UNSAVE, kẹp 0–100 rồi sắp lại. Cache `ket_qua_goi_y` giữ điểm nội dung; re-rank chạy mỗi lần đọc nên phản ánh hành vi mới nhất.

...

### 10.7 Admin & thống kê

...

## 11. Triển khai AI service — Realm C

...

## 12. Kiến trúc sự kiện async (M37)

- Sự kiện duy nhất hiện tại: `ThongBaoEmailEvent` (record `notifId`, `email`, `title`, `content`) phát bởi `ThongBaoService.thongBaoDoiTrangThai` sau khi ghi dòng `EMAIL` trạng thái `QUEUED` trong cùng transaction đổi trạng thái.
- `ThongBaoEmailListener` — `@Component`, `@Async("mailExecutor")`, `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`: nhận event sau commit, gọi `MailService.sendApplicationStatusEmail`, thành công → `ThongBaoRepository.markSent(notifId, now)` chuyển `QUEUED` → `SENT` + `sent_at`, log info; lỗi `RuntimeException` → `ThongBaoRepository.markFailed(notifId, now)` chuyển `QUEUED` → `FAILED`, log warn — không ném ra ngoài.
- `AsyncConfig.mailExecutor` — `ThreadPoolTaskExecutor` bean tên `mailExecutor` (corePoolSize 2, max 4, queue unbounded, thread name prefix `mail-exec-`) để gửi email không giữ transaction/làm chậm request.
- Kiến trúc này là hình mẫu cho các async event AFTER_COMMIT trong hệ thống (dựa trên `JobAnalysisRequestedEvent` + `JobAnalysisListener` sẵn có).

## 13. Bảo mật

...

## 14. Hiệu năng

...

## 15. Khả năng observability

...

## 16. Kiến trúc triển khai

...

## 17. Ghi chú triển khai Azure Functions / Serverless

...

## 18. Kiến trúc Frontend — Realm A

...

## 19. Kiến trúc chung & tích hợp

...

## 20. YOLO / demo

...

## 21. Chốt yêu cầu chất lượng (NFR)

### 21.1 Phân quyền (M-09)

...

### 21.2 Thông báo (FR-26, NFR-09)

- M31: thông báo `IN_APP` + `EMAIL` mỗi lần đổi trạng thái (FR-26).
- M36: đọc thông báo trong hệ thống, lọc chưa đọc, đánh dấu đã đọc (QT-13, UC-14).
- M37: email gửi qua `SmtpMailService` (Spring Mail) sau commit, ghi trạng thái `QUEUED` → `SENT`/`FAILED` trong `thong_bao` kênh `EMAIL`; lỗi SMTP không làm hỏng việc đổi trạng thái (NFR-09). Executor async `mailExecutor` + `@TransactionalEventListener(AFTER_COMMIT)`.

### 21.3 Trích xuất CV (NFR-07)

...

### 21.4 Email thật qua nhà cung cấp (M37 — chưa chọn)

- Chưa chọn nhà cung cấp email cụ thể (SMTP raw / SendGrid / Gmail / v.v.). Cấu hình `MAIL_*` trong `.env.example` đã có (SendGrid/Gmail mẫu), `MAIL_ENABLED=false` mặc định → `LoggingMailService`.
- Không provision, không lưu secret/thô, không commit khóa API.
- Verify API thật khi có mật khẩu CSDL local PostgreSQL 17 và `.env` đọc được: bật `MAIL_ENABLED=true`, cấu hình `MAIL_HOST/PORT/USERNAME/PASSWORD`, thay `LoggingMailService` bằng `SmtpMailService`, gửi email thực cho ứng viên, kiểm trạng thái `SENT`/`FAILED` trong `thong_bao`.

## 22. Roadmap & tiến độ (liên kết)

- Đọc `docs/03-san-pham/roadmap.md` để xem tiến độ từng M-x và module.
- Đọc `docs/03-san-pham/changelog.md` để xem các thay đổi đã ghi nhận theo version/M-x.

## 23. Chức năng cần tài liệu bổ sung

...

## 24. Chú thích

- 2026-12-08 · Migrations: `V1`–`V5` đã áp dụng, `V6__danh_muc_unique_ten.sql` thêm `UNIQUE (type, lower(name))` trên `danh_muc` để mã lỗi `DANH_MUC_NAME_DUPLICATE` (409) có ràng buộc CSDL thật.
- 2026-12-08 · Lưu ý truy vấn PostgreSQL: cột kiểu ENUM (`loai_danh_muc`, `vai_tro_tai_khoan`, …) phải so sánh qua `::text`/`cast(... as string)` khi tham số là varchar/null; cột `jsonb` phải `CAST(? AS jsonb)` khi ghi bằng `JdbcTemplate`.
