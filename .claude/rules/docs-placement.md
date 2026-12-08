# Rule: Docs Placement

Level: MANDATORY

## Kích hoạt
Mỗi khi tạo mới hoặc di chuyển một file tài liệu `.md`.

## Hành vi bắt buộc
1. Mọi file `.md` phải nằm đúng nhóm trong `docs/`:
   - `01-tong-quan/` — bối cảnh, phạm vi, người dùng.
   - `02-ky-thuat/` — business-flows, architecture, thiết kế kỹ thuật.
   - `03-san-pham/` — roadmap, changelog, tài liệu sản phẩm.
   - `04-van-hanh/` — runbook, sự cố, vận hành.
2. Không để file `.md` rác ở thư mục gốc repo (trừ `CLAUDE.md`, `README.md`).
3. Mỗi file mới phải thêm **một dòng** vào bảng "Danh mục tài liệu" trong `docs/README.md`.
4. Nếu file không thuộc nhóm nào, ghi rõ lý do trong `docs/README.md`.

## Phạm vi file được sửa
- File tài liệu mới/cũ trong `docs/`.
- `docs/README.md` (index).

## Ngoại lệ
- File cấu hình agent (`.claude/**`) không tính là tài liệu dự án.

## Định dạng output
- Đường dẫn file + dòng index đã thêm (nếu có).
