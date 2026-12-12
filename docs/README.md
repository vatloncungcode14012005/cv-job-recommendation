# Docs — Index tài liệu dự án

Website tuyển dụng gợi ý việc làm cho ứng viên dựa trên CV.
Mỗi file `.md` mới phải được thêm một dòng vào bảng dưới đây (xem rule `docs-placement`).

## Cấu trúc thư mục
- `01-tong-quan/` — ý tưởng, phạm vi, người dùng, bối cảnh.
- `02-ky-thuat/` — nghiệp vụ, kiến trúc, thiết kế kỹ thuật.
- `03-san-pham/` — roadmap, changelog, tài liệu sản phẩm.
- `04-van-hanh/` — runbook, sự cố, vận hành.

## Danh mục tài liệu

| Thư mục | File | Nội dung |
|---|---|---|
| (gốc) | `CLAUDE.md` | Hợp đồng làm việc giữa nhóm và AI |
| 02-ky-thuat | `business-flows.md` | 15 quy trình nghiệp vụ QT-01→QT-15 (nguồn sự thật nghiệp vụ) |
| 02-ky-thuat | `architecture.md` | Kiến trúc hệ thống 24 mục (tạo khi bắt đầu kỹ thuật) |
| 03-san-pham | `roadmap.md` | Bảng tiến độ module + milestone M0–M49 |
| 03-san-pham | `changelog.md` | Lịch sử thay đổi sản phẩm |
| 03-san-pham | `danh-gia-ai-thuc-nghiem.md` | Số liệu đánh giá AI trên dữ liệu thật: F1 trích xuất kỹ năng, Precision/Recall/NDCG@10, quét trọng số α/β/γ (NFR-03, M46) |
| 04-van-hanh | `runbook-db.md` | Hướng dẫn khởi tạo CSDL PostgreSQL 17 local + pgvector (không Docker) |
| 04-van-hanh | `runbook-local.md` | Chạy toàn bộ hệ thống local (PostgreSQL, AI, API, web) bằng script, health check và xử lý sự cố |

## Thứ tự đọc
1. `CLAUDE.md`
2. `docs/README.md`
3. `docs/02-ky-thuat/business-flows.md`
4. `docs/03-san-pham/roadmap.md`
5. `docs/02-ky-thuat/architecture.md` (khi làm kỹ thuật)
