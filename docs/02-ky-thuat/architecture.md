# Kiến trúc hệ thống — Website tuyển dụng gợi ý việc làm dựa trên CV

> Cập nhật: 2026-12-11 · Đồng bộ với mã nguồn Giai đoạn 1–5 và báo cáo Phần 1–5.
> Mỗi thay đổi kiến trúc đều được ghi nhận tại đây và trong `docs/03-san-pham/changelog.md`.

---

## 1. Tổng quan sản phẩm

Hệ thống kết nối **Ứng viên** và **Nhà tuyển dụng**, ứng dụng xử lý ngôn ngữ tự nhiên (NLP) và tìm kiếm vector để đọc CV (PDF/DOCX), trích xuất có cấu trúc kỹ năng/kinh nghiệm/học vấn, sau đó gợi ý **Top-10 việc làm phù hợp nhất** (ngưỡng BR-09 ≥ 40%) kèm điểm tương thích và danh sách kỹ năng khớp/thiếu minh bạch.

## 2. Phạm vi sản phẩm

- **Trong phạm vi (MVP)**: Đăng ký/xác thực email, đăng nhập JWT + Refresh Token xoay vòng, quên/đặt lại/đổi mật khẩu, phân quyền 4 vai trò; hồ sơ ứng viên, bật/tắt hiển thị, tải tối đa 5 CV, trích xuất bất đồng bộ và xác nhận hồ sơ; tìm kiếm/lọc tin, gợi ý việc làm lai kết hợp re-ranking nhẹ theo hành vi, việc làm tương tự; đăng tin, kiểm duyệt tin, ứng tuyển (chốt snapshot điểm/kỹ năng), theo dõi/rút hồ sơ, xử lý hồ sơ ứng tuyển, gợi ý ứng viên cho tin; thông báo `IN_APP` + `EMAIL` (SMTP); quản trị người dùng, danh mục ngành nghề/kỹ năng kèm `aliases` và thống kê; tự động đóng tin hết hạn và dọn tệp CV quá 30 ngày (NFR-06).
- **Ngoài phạm vi**: Ứng dụng di động native, thanh toán/gói trả phí, phỏng vấn video, tích hợp site tuyển dụng bên ngoài, bài kiểm tra năng lực tự động, đa ngôn ngữ giao diện (giao diện chỉ tiếng Việt; CV hỗ trợ tiếng Việt và tiếng Anh).

## 3. Mục tiêu sản phẩm

- Rút ngắn thời gian tìm việc cho ứng viên thông qua trích xuất CV tự động và gợi ý Top-10 có giải thích rõ ràng.
- Nâng cao hiệu quả sàng lọc hồ sơ cho nhà tuyển dụng bằng xếp hạng snapshot điểm tương thích và gợi ý ứng viên phù hợp (BR-05).
- Đảm bảo hiệu năng (NFR-01 < 5s cho gợi ý, NFR-02 < 3s cho danh sách), bảo mật (NFR-04, NFR-05), quyền riêng tư theo Nghị định 13/2023/NĐ-CP (NFR-06) và giao diện responsive trên Desktop/Tablet/Mobile (NFR-07).

## 4. Các vai trò hệ thống

| Vai trò | Quyền hạn chính |
|---|---|
| **Khách (Guest)** | Tìm kiếm/lọc/xem chi tiết tin công khai (`M-01`, `M-02`), xem danh mục, đăng ký (`A-01`), đăng nhập/khôi phục mật khẩu (`A-02`). |
| **Ứng viên (`CANDIDATE`)** | Quản lý hồ sơ & hiển thị (`M-04`), tải/quản lý tối đa 5 CV & xác nhận hồ sơ (`M-03`), xem gợi ý Top-10/lưu/bỏ qua (`M-01`), ứng tuyển (`M-02`), theo dõi & rút hồ sơ (`M-05`), nhận thông báo (`M-06`), rút đồng ý dữ liệu cá nhân (`DELETE /api/v1/candidates/me`). |
| **Nhà tuyển dụng (`EMPLOYER`)** | Quản lý hồ sơ công ty & soạn/gửi duyệt tin (`M-N1`), quản lý tin & xử lý hồ sơ ứng tuyển theo ma trận Bảng 5.20 (`M-N2`), xem danh sách & hồ sơ ứng viên gợi ý (`M-N3`), nhận thông báo khi ứng viên rút hồ sơ (`M-06`). |
| **Quản trị viên (`ADMIN`)** | Kiểm duyệt/duyệt/từ chối tin (`M-A1`), xem thống kê tổng quan, khóa/mở khóa tài khoản (chặn tự khóa) và CRUD danh mục ngành nghề/kỹ năng kèm `aliases` (`M-A2`). |

## 5. Kiến trúc tổng thể

### 5.1 Cấu trúc dịch vụ (3 lớp + 1 CSDL)

1. **Frontend (`frontend/`)**: React 19 + TypeScript + Vite 8 + Tailwind CSS v4 + React Router (`http://localhost:5173`), proxy `/api` → Backend `:8080`.
2. **Backend API (`backend/`)**: Java 17 + Spring Boot 3.5.16 (`http://localhost:8080`) — trung tâm xử lý nghiệp vụ, bảo mật JWT, quản lý CSDL PostgreSQL, lập lịch `@Scheduled`, tác vụ bất đồng bộ `@Async` và gọi nội bộ dịch vụ AI.
3. **AI Service (`ai-service/`)**: Python FastAPI + Uvicorn (`http://localhost:8000`) — dịch vụ stateless nội bộ thực hiện trích xuất CV (`PyMuPDF`, `pdfplumber`, `python-docx`), phân tích tin, sinh vector 384 chiều (`paraphrase-multilingual-MiniLM-L12-v2`) và chấm điểm lai. Không kết nối trực tiếp CSDL (NFR-10).
4. **Cơ sở dữ liệu**: PostgreSQL 17 local + extension `pgvector` (`vector(384)` và 2 chỉ mục HNSW), quản trị lược đồ bằng Flyway (`V1`–`V7`).

### 5.2 Tách lớp và cấu trúc package theo miền (Backend — Bước 5.2)

Toàn bộ mã nguồn Backend dưới `vn.tuyendung.backend` được tổ chức theo **8 miền nghiệp vụ** rõ ràng (mỗi miền chia các lớp `controller`, `service`, `repository`, `entity`, `dto`, `exception`, `config`, `security`):

- `vn.tuyendung.backend.auth`: Đăng ký, xác thực email, JWT/Refresh Token, đổi/đặt lại mật khẩu, `SecurityConfig`, `JwtAuthenticationFilter`.
- `vn.tuyendung.backend.candidate`: Hồ sơ ứng viên, bật/tắt hiển thị, tải/xóa mềm/dọn tệp CV, trích xuất CV, xác nhận hồ sơ, ứng tuyển/rút hồ sơ, phản hồi và tin đã lưu.
- `vn.tuyendung.backend.employer`: Hồ sơ công ty, xử lý hồ sơ ứng tuyển của NTD, xem ứng viên gợi ý cho tin.
- `vn.tuyendung.backend.job`: Soạn/sửa/gửi duyệt/đóng tin, tìm kiếm tin công khai, tin tương tự, phân tích tin bất đồng bộ, tự động đóng tin hết hạn.
- `vn.tuyendung.backend.recommendation`: Sinh vector hồ sơ, truy vấn pgvector Top-30, chấm điểm lai, re-ranking hành vi, cache `ket_qua_goi_y`.
- `vn.tuyendung.backend.notification`: Thông báo `IN_APP`, phát sự kiện `ThongBaoEmailEvent` và listener gửi email `ThongBaoEmailListener`.
- `vn.tuyendung.backend.admin`: Duyệt/từ chối tin, quản lý tài khoản, CRUD danh mục ngành nghề/kỹ năng, thống kê hệ thống.
- `vn.tuyendung.backend.common`: Cấu hình chung (`AiClientConfig`, `AsyncConfig`, `OpenApiConfig`), chuẩn lỗi (`ApiError`, `GlobalExceptionHandler`, `TraceIdFilter`), giới hạn tần suất (`common.ratelimit`), dịch vụ mail (`MailService`, `SmtpMailService`, `LoggingMailService`) và chuẩn hóa từ điển kỹ năng (`SkillCatalogMatcher`).

## 6. Kiến trúc dữ liệu (PostgreSQL 17 + pgvector)

- **16 bảng vật lý** (Flyway `V1`–`V7`): `tai_khoan`, `refresh_token`, `ho_so_ung_vien`, `cv`, `ky_nang_ung_vien`, `kinh_nghiem`, `hoc_van`, `ho_so_cong_ty`, `tin_tuyen_dung`, `tin_ky_nang`, `ho_so_ung_tuyen`, `embedding`, `ket_qua_goi_y`, `phan_hoi`, `thong_bao`, `danh_muc`.
- **14 kiểu ENUM**, **25 khóa ngoại**, ràng buộc duy nhất có điều kiện (`uq_cv_primary_active`, `uq_ung_tuyen_active`), ràng buộc `UNIQUE (type, lower(name))` trên `danh_muc` (`V6`), cột xóa mềm `ho_so_ung_vien.deleted_at` và `cv.deleted_at`/`file_purged_at` (NFR-06).
- **2 chỉ mục HNSW (`vector_cosine_ops`)** trên `embedding(vector)`: một cho `WHERE job_id IS NOT NULL` (gợi ý việc làm cho ứng viên & việc làm tương tự) và một cho `WHERE profile_id IS NOT NULL` (gợi ý ứng viên cho NTD — `V7`).
- Lưu ý truy vấn PostgreSQL: cột kiểu ENUM so sánh qua `::text`/`cast(... as string)` khi tham số là varchar/null; cột `jsonb` ghi qua `CAST(? AS jsonb)` khi dùng `JdbcTemplate`.

## 7. Thiết kế giao diện (Frontend — 13 màn hình Responsive)

- **Xác thực**: `A-01` Đăng ký + xác thực email (`RegisterPage`, `VerifyEmailPage`), `A-02` Đăng nhập + quên/đặt lại mật khẩu (`LoginPage`, `ForgotPasswordPage`, `ResetPasswordPage`) và modal Đổi mật khẩu (`ChangePasswordModal`).
- **Khách & Ứng viên**: `M-01` Trang chủ tìm kiếm & Top-10 gợi ý (`HomePage`), `M-02` Chi tiết tin & ứng tuyển (`JobDetailPage`), `M-03` Quản lý CV & xác nhận hồ sơ (`CandidateCvPage`), `M-04` Hồ sơ cá nhân & bật/tắt hiển thị (`CandidateProfilePage`), `M-05` Hồ sơ đã nộp (`CandidateApplicationsPage`), `M-06` Thông báo dùng chung 3 vai trò (`NotificationsPage`).
- **Nhà tuyển dụng**: `M-N1` Hồ sơ công ty & soạn tin (`EmployerJobComposePage`), `M-N2` Quản lý tin & hồ sơ ứng tuyển (`EmployerJobsAndApplicationsPage`), `M-N3` Ứng viên gợi ý cho tin (`EmployerCandidateSuggestionsPage`).
- **Quản trị viên**: `M-A1` Kiểm duyệt tin (`AdminJobModerationPage`), `M-A2` Thống kê, quản lý người dùng & danh mục (`AdminDashboardPage`).
- **Tiện ích chung**: `apiClient.ts` tự gắn `Bearer` token, single-flight refresh `/api/v1/auth/refresh` khi gặp `401`, ánh xạ mã lỗi sang `MSG-01..MSG-15`; `Navbar.tsx` hỗ trợ menu mobile responsive và chuông đếm thông báo chưa đọc.

## 8. Chứng thực, Phân quyền & Bảo mật

- **JWT + Refresh Token xoay vòng**: Access token (60 phút), refresh token lưu bản băm SHA-256 trong `refresh_token` (30 ngày), thu hồi toàn bộ khi đổi/đặt lại mật khẩu hoặc đăng xuất.
- **Phân quyền RBAC**: `JwtAuthenticationFilter` đọc lại trạng thái tài khoản từ CSDL mỗi request (chặn ngay `LOCKED` bằng `403 AUTH_ACCOUNT_LOCKED` — BR-10), kết hợp rule URL trong `SecurityConfig` và `@PreAuthorize`.
- **Rate Limiting (`vn.tuyendung.backend.common.ratelimit`)**:
  - `SlidingWindowRateLimiter` + `RateLimitInterceptor` + `RateLimitConfig` (`app.rate-limit.enabled=true`).
  - Bảo vệ `POST /api/v1/auth/login` (10 req / 60s theo IP), `POST /api/v1/auth/forgot-password` (5 req / 60s theo IP) và các endpoint gợi ý AI (`GET /candidates/me/recommendations`, `POST /candidates/me/recommendations/refresh`, `GET /employers/me/jobs/{jobId}/suggestions`: 20 req / 60s theo `accountId`).
  - Vượt ngưỡng trả HTTP `429 Too Many Requests`, header `Retry-After` và payload `{"error":{"code":"RATE_LIMITED",...},"traceId":"..."}`.
- **Token nội bộ `SERVICE_TOKEN`**: Đồng bộ giữa Backend (`X-Service-Token`) và `ai-service` (`_kiem_token`); mọi lời gọi `/internal/v1/*` thiếu hoặc sai token trả `401 AI_UNAUTHORIZED`.

## 9. Triển khai Backend — Các luồng cốt lõi

### 9.1 Xử lý hồ sơ ứng tuyển (M28–M30)

- `GET /api/v1/employers/me/jobs/{jobId}/applications`: xếp giảm dần theo điểm snapshot `match_score` (NULL xuống cuối), loại bỏ hồ sơ `WITHDRAWN`.
- `PUT /api/v1/employers/me/jobs/{jobId}/applications/{applicationId}/status`: `UngTuyenNhaTuyenDungService.capNhatTrangThai` dùng cập nhật có điều kiện trạng thái `UPDATE ... WHERE status = ... RETURNING` chống tranh chấp (409 `UNG_TUYEN_INVALID_STATUS`).

### 9.2 Thông báo trong hệ thống & Email bất đồng bộ (M31, M36, M37)

- `ThongBaoService`: ghi đồng thời kênh `IN_APP` (`SENT`) và kênh `EMAIL` (`QUEUED`) trong cùng transaction đổi trạng thái hoặc rút hồ sơ, phát `ThongBaoEmailEvent`.
- `ThongBaoEmailListener` (`@Async("mailExecutor")`, `@TransactionalEventListener(AFTER_COMMIT)`): gửi email qua `MailService`; thành công → `SENT` + `sent_at`, lỗi → `FAILED` (không làm hỏng giao dịch nghiệp vụ — NFR-09).
- `MailService` (`vn.tuyendung.backend.common.service.MailService`):
  - `LoggingMailService` (`app.mail.enabled=false`, mặc định): ghi log liên kết xác thực/đặt lại mật khẩu.
  - `SmtpMailService` (`app.mail.enabled=true`): gửi SMTP thật qua `JavaMailSender` (UTF-8, `default-encoding=UTF-8`, timeout 5000ms), sinh liên kết `${app.public-url}/verify-email?token=...` và `${app.public-url}/reset-password?token=...` (mặc định `APP_PUBLIC_URL=http://localhost:5173`).

### 9.3 Gợi ý việc làm & Re-ranking hành vi (M14–M17, M32–M33)

- Truy vấn pgvector Top-30 bằng khoảng cách cosine `<=>` (lọc cứng tin `APPROVED`, còn hạn, chưa ứng tuyển), gửi sang `ai-service` chấm điểm lai $(\alpha=0.60, \beta=0.40, \gamma=0.00)$ kèm hiệu chỉnh lương/địa điểm (không phạt địa điểm với tin `REMOTE`). Trọng số chốt ngày 2026-12-12 từ thực nghiệm NFR-03 trên 27 CV + 80 tin thật (P@10 0.9148, NDCG@10 0.8621) — xem `docs/03-san-pham/danh-gia-ai-thuc-nghiem.md`.
- `RecommendationBehaviorReranker` chạy trước khi cắt Top-10 và lọc ngưỡng BR-09 ≥ 40%: hạ `-10` điểm cho tin `SKIP`, cộng nhẹ `+2..+3` điểm cho tin có độ tương đồng vector cao với tin đã `SAVE`/`APPLY`, không xóa tin `UNSAVE`.
- Cache `ket_qua_goi_y` (TTL 30 phút) tự vô hiệu hóa khi hồ sơ/CV đổi, tin đóng hoặc có tin mới duyệt + phân tích xong.

### 9.4 Tác vụ định kỳ (`@Scheduled`)

- `AutoCloseJobService` (mặc định mỗi giờ): đóng tin `APPROVED` quá hạn sang `CLOSED` và vô hiệu hóa cache gợi ý liên quan.
- `CvFilePurgeService` (mặc định 02:30 hằng ngày): dọn tệp CV vật lý đã xóa mềm quá 30 ngày, ghi `file_purged_at` và trả cờ `fileAvailable=false` (`MSG-13`).
- `JobAnalysisRetryScheduler` (mặc định mỗi 5 phút, chờ 2 phút sau khi khởi động): tìm tin `APPROVED` chưa có vector trong `embedding` và phân tích lại, tối đa 5 tin mỗi vòng (`app.job-analysis.retry-batch-size`). Lưới an toàn cho M27/FR-15 vì lần gọi ai-service đầu tiên phải nạp model nên dễ vượt thời gian chờ. Ngoài ra `JobAnalysisListener` tự thử lại một lần sau `app.job-analysis.retry-delay-ms` (mặc định 20 giây) trước khi bỏ cuộc.

## 10. Dịch vụ AI (`ai-service/`)

- `POST /internal/v1/cv-analysis/extract`: đọc PDF (`pdfplumber` + `PyMuPDF`) và DOCX (`python-docx`), kiểm tra ngôn ngữ Việt/Anh (`CV_UNSUPPORTED_LANGUAGE`), trích xuất có cấu trúc kỹ năng (khớp `skill_catalog` + `aliases`), chức danh, kinh nghiệm và học vấn.
- `POST /internal/v1/embeddings/profile`: sinh vector 384 chiều chuẩn hóa L2 bằng `paraphrase-multilingual-MiniLM-L12-v2`.
- `POST /internal/v1/job-analysis/extract`: trích kỹ năng (tránh khớp nhầm từ ngắn có dấu tiếng Việt), `min_experience`, `job_level` và sinh vector 384 chiều.
- `POST /internal/v1/recommendations/candidate` & `/job`: chấm điểm lai, khớp kỹ năng theo cả `category_id` và tên chuẩn hóa, trả danh sách kỹ năng khớp/thiếu.

## 11. Hiệu năng, Khả năng quan sát & Triển khai local

- **Ngân sách thời gian (NFR-01, NFR-02)**: `aiRecommendationRestClient` dùng timeout đọc `1,5s` + tối đa `1` retry cách `0,5s` (tối đa `3,5s`), riêng tác vụ bất đồng bộ trích xuất CV/tin dùng `30s`. Kết quả đo E2E thực tế: gợi ý cold `65.48 ms`, warm `22.88 ms`, gợi ý ứng viên `72.21 ms` (< 5s); các trang danh sách `35.6 – 98.4 ms` (< 3s).
- **Observability**: `TraceIdFilter` gắn `X-Trace-Id` và MDC `traceId` xuyên suốt log và mọi phản hồi lỗi `ApiError`; Spring Boot Actuator `/actuator/health` và Swagger UI tại `/swagger-ui.html`.
- **Triển khai local**: `.\run-all.ps1` khởi động đồng bộ PostgreSQL 17, `ai-service` (8000), `backend` (8080) và `frontend` (5173) với kiểm tra health check; `.\stop-all.ps1` dừng sạch toàn bộ tiến trình. Xem chi tiết tại `docs/04-van-hanh/runbook-local.md` và `docs/04-van-hanh/runbook-db.md`.
