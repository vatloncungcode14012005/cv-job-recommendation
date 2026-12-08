# /architecture-plan — Dựng tài liệu kiến trúc 24 mục

## Mục đích
Sinh `docs/02-ky-thuat/architecture.md` theo khung 24 mục, làm "hợp đồng kiến trúc" mà AI buộc phải đọc và tôn trọng trước khi viết code.

## Đầu vào
- `CLAUDE.md`, `business-flows.md`, `roadmap.md`.
- Ràng buộc: stack, số người làm, môi trường deploy, ngân sách.

## Các bước
1. Đọc `CLAUDE.md`, `business-flows.md`, `roadmap.md`.
2. Đề xuất 3 phương án kiến trúc (đơn giản nhất → mở rộng được), nêu đánh đổi; **dừng chờ người dùng chọn**.
3. Sau khi chốt, ghi `architecture.md` đủ 24 mục (xem rule `architecture-sync`), mỗi mục 4–10 dòng.
4. Ưu tiên sơ đồ Mermaid cho §4 (kiến trúc hệ thống), §6 (request flow), §12 (dependency graph).
5. Thêm header đồng bộ: Cập nhật / Đồng bộ tới commit / Trạng thái.
6. Mục nào chưa chắc ghi `⛔` thay vì bịa. Cuối file thêm changelog 1 dòng.

## Output
- `docs/02-ky-thuat/architecture.md` (24 mục + header + changelog).
- Cập nhật `docs/README.md` nếu tạo mới.

## Điều kiện dừng
- DỪNG chờ người dùng chốt kiến trúc trước khi code module đầu tiên.
