# Rule: Roadmap Sync

Level: MANDATORY

## Kích hoạt
Mỗi khi hoàn thành một việc có trong `docs/03-san-pham/roadmap.md` (một milestone Mx) hoặc khi phạm vi thay đổi.

## Hành vi bắt buộc
1. Cập nhật trạng thái module/milestone trong `docs/03-san-pham/roadmap.md` **trong cùng lượt làm việc**.
2. **Không tự tick ✅** — chỉ người dùng được chuyển sang ✅. AI chỉ được đánh dấu 🟡 (đang làm) và ghi chú tiến độ.
3. Khi thêm việc mới, chia thành milestone Mx (mỗi mốc ≤ 1 ngày công), gắn mã QT-xx/FR-xx liên quan.
4. Thêm một dòng vào mục Changelog của roadmap (ngày · thay đổi · trạng thái).

## Phạm vi file được sửa
- `docs/03-san-pham/roadmap.md`.
- `docs/03-san-pham/changelog.md` (nếu có).

## Ngoại lệ
- Việc nhỏ không nằm trong roadmap: ghi chú lại, không tạo milestone rác.

## Định dạng output
- Báo lại: milestone đã đổi, trạng thái mới, dòng changelog đã thêm.
