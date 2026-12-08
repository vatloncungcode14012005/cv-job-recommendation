# CLAUDE.md — Hợp đồng làm việc giữa nhóm và AI

## 1. Dự án
Website tuyển dụng gợi ý việc làm cho ứng viên dựa trên CV (đồ án học phần).
Hệ thống kết nối Ứng viên và Nhà tuyển dụng: đọc CV, trích xuất kỹ năng/kinh nghiệm/học vấn,
gợi ý Top-10 việc làm phù hợp kèm điểm tương thích và lý do.

## 2. Người dùng và vai trò
- Khách (Guest): xem/tìm tin, đăng ký, đăng nhập.
- Ứng viên (Candidate): quản lý hồ sơ, tải CV, nhận gợi ý, ứng tuyển, theo dõi trạng thái.
- Nhà tuyển dụng (Employer): hồ sơ công ty, đăng/gửi duyệt tin, xử lý hồ sơ, xem ứng viên gợi ý.
- Quản trị viên (Admin): duyệt tin, quản lý người dùng/danh mục, xem thống kê.

## 3. Phạm vi MVP
Trong phạm vi:
- Đăng ký/đăng nhập/khôi phục mật khẩu, phân quyền theo vai trò.
- Hồ sơ ứng viên + tải CV + trích xuất + ứng viên xác nhận.
- Gợi ý việc làm (content-based + re-ranking nhẹ theo hành vi).
- Đăng tin + duyệt tin + ứng tuyển + xử lý hồ sơ ứng tuyển.
- Thông báo qua email và trong hệ thống.
- Trang quản trị và thống kê cơ bản.

Ngoài phạm vi: ứng dụng di động native, thanh toán/gói trả phí, phỏng vấn video,
tích hợp site tuyển dụng ngoài, bài test năng lực tự động, đa ngôn ngữ (chỉ tiếng Việt).

## 4. Stack
- Backend: Java 17/21 + Spring Boot 3 (Spring Security JWT, Spring Data JPA, Flyway, @Async, @Scheduled).
- Dịch vụ AI: Python FastAPI (PyMuPDF/pdfplumber, python-docx, sentence-transformers
  `paraphrase-multilingual-MiniLM-L12-v2`).
- CSDL: PostgreSQL 17 local + extension pgvector (vector(384), chỉ mục HNSW).
- Frontend: React + TypeScript, responsive.
- Email: SMTP / SendGrid qua Spring Mail.

## 5. Lệnh chạy và kiểm thử
- Backend: `backend/run-local.ps1` (tự nạp `.env`) · test: `./mvnw test`
- Dịch vụ AI: `uvicorn app.main:app --reload` · test: `pytest`
- Frontend: `npm run dev` · test: `npm run test` · build: `npm run build`
- CSDL: PostgreSQL 17 local (service Windows) · tạo DB: `db/setup-local-db.ps1` · pgvector: `db/pgvector.sql`

## 6. Quy ước
- Ngôn ngữ trao đổi và tài liệu: tiếng Việt. Code, tên bảng/cột: tiếng Việt không dấu (theo Phần 5).
- Mã truy vết giữ nguyên: FR-xx, UC-xx, BR-xx, QT-xx, MSG-xx khi tham chiếu.
- Mỗi thay đổi kiến trúc phải cập nhật `docs/02-ky-thuat/architecture.md` và ghi changelog.
- Mỗi việc hoàn thành phải cập nhật `docs/03-san-pham/roadmap.md`.
- Mỗi file `.md` mới phải nằm đúng thư mục và thêm một dòng vào `docs/README.md`.

## 7. Điều cấm
- Không viết code khi `business-flows.md` và `roadmap.md` chưa được duyệt.
- Không tự tick ✅ trong roadmap — chỉ người dùng được tick.
- Không tạo tài liệu ngoài `docs/` mà không thêm vào index.
- Không lưu mật khẩu dạng thô, không commit secret/khóa API.

## 8. Thứ tự đọc tài liệu mỗi phiên
1. `CLAUDE.md`
2. `docs/README.md` (index)
3. `docs/02-ky-thuat/business-flows.md` (nghiệp vụ)
4. `docs/03-san-pham/roadmap.md` (tiến độ)
5. `docs/02-ky-thuat/architecture.md` (chỉ khi làm việc kỹ thuật)
