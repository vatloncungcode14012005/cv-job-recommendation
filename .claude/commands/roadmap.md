# /roadmap — Sinh/cập nhật roadmap từ business-flows

## Mục đích
Từ `docs/02-ky-thuat/business-flows.md` (đã duyệt), sinh `docs/03-san-pham/roadmap.md` — bảng điều khiển tiến độ.

## Đầu vào
- `docs/02-ky-thuat/business-flows.md` (trạng thái Đã duyệt).
- Ràng buộc tiến độ/thời gian nếu có.

## Các bước
1. Đọc `business-flows.md` và `roadmap.md` hiện có.
2. Với mỗi quy trình QT-xx, tạo/cập nhật một module, gắn mã QT-xx và FR-xx liên quan.
3. Bảng tổng quan: **# / Module / Trạng thái / Còn lại**.
4. Chia việc còn lại thành các mốc `M1, M2…` (mỗi mốc ≤ 1 ngày công).
5. Đánh dấu 🔑 cho việc cần người dùng quyết định (API key, dịch vụ trả phí, chọn nhà cung cấp).
6. Giữ nguyên quy ước: ✅ xong · 🟡 đang làm · ⬜ chưa làm · 🔑 cần quyết định.

## Output
- Ghi vào `docs/03-san-pham/roadmap.md`.
- Thêm một dòng changelog ở cuối roadmap.

## Điều kiện dừng
- **Không tự tick ✅ — chỉ người dùng được tick.**
- DỪNG sau khi ghi, chờ người dùng duyệt roadmap trước khi bắt đầu code.
