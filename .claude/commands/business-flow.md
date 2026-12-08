# /business-flow — Sinh/cập nhật quy trình nghiệp vụ

## Mục đích
Biến yêu cầu thô thành quy trình nghiệp vụ chuẩn trong `docs/02-ky-thuat/business-flows.md`, **chỉ mô tả nghiệp vụ, không nêu công nghệ**.

## Đầu vào
Yêu cầu thô của người dùng (gạch đầu dòng), phạm vi MVP, actor liên quan.

## Các bước
1. Đọc `CLAUDE.md` và `docs/02-ky-thuat/business-flows.md` (nếu đã có).
2. Đối chiếu yêu cầu thô với các quy trình hiện có; xác định QT mới hay cập nhật QT cũ.
3. Với mỗi quy trình, điền đủ:
   - Mã `QT-xx`, tóm tắt 1–2 câu, điều kiện trước/sau.
   - Bảng luồng chính: **Bước / Ai / Hành động / Hệ thống xử lý**.
   - Bảng luồng lỗi: **Mã / Tình huống / Hệ thống xử lý / Thông báo cho người dùng**.
   - Quy tắc nghiệp vụ `BR-xx`.
4. Phủ đủ 3 nhóm: luồng thành công, luồng lỗi, luồng phân quyền.
5. Giữ nguyên mã FR-xx, UC-xx, BR-xx khi tham chiếu.
6. Cập nhật bảng danh mục và header (Cập nhật / Trạng thái: ⛔ Chờ duyệt).

## Output
- Ghi vào `docs/02-ky-thuat/business-flows.md`.
- Thêm một dòng vào `docs/README.md` nếu tạo file mới.

## Điều kiện dừng
- **DỪNG sau khi ghi, chờ người dùng duyệt.** Không tự sinh roadmap khi chưa được duyệt.
- Nội dung nào chưa chắc thì ghi `⛔` thay vì bịa.
