# Rule: Architecture Sync — Chốt kiến trúc trước khi code, cập nhật ngay khi kiến trúc đổi

Level: MANDATORY

## Kích hoạt
1. Bắt đầu làm việc trên dự án chưa có tài liệu kiến trúc.
2. Mỗi khi code làm thay đổi kiến trúc: thêm service, module, bảng DB, tích hợp ngoài, endpoint, job, biến môi trường…

## Hành vi bắt buộc
1. Dự án chưa có `docs/02-ky-thuat/architecture.md` → chạy `/architecture-plan` để dựng tài liệu 24 mục; **người dùng chốt trước khi viết code mới**.
2. Sau đó, mọi thay đổi kiến trúc **phải cập nhật** `docs/02-ky-thuat/architecture.md` trong cùng lượt làm việc. Không để tài liệu lệch với code.
3. Header đồng bộ ở đầu file:
   > Cập nhật: YYYY-MM-DD · Đồng bộ tới commit: `abc1234` · Trạng thái: ✅ Đã chốt (YYYY-MM-DD)
4. Ký hiệu: ✅ có trong code · ⛔ đã chốt chưa code · ⚠️ lệch/cần xem lại · ~~gạch~~ đã bỏ.
5. Changelog mỗi lần sửa **một dòng**: `— YYYY-MM-DD · <commit> · <thay đổi> · mục: §4, §5, §9`.

## Khung 24 mục của architecture.md
1. Tổng quan dự án · 2. Tech Stack · 3. Cấu trúc thư mục · 4. Kiến trúc hệ thống · 5. Data model ·
6. Request Flow · 7. Authentication · 8. Authorization · 9. Database · 10. API Architecture ·
11. Screens · 12. Dependency Graph · 13. External Services · 14. Configuration · 15. Logging ·
16. Error Handling · 17. Security · 18. Performance · 19. Scalability · 20. Deployment ·
21. Testing · 22. Coding Convention · 23. Design Pattern · 24. Skills Map

## Phạm vi file được sửa
- `docs/02-ky-thuat/architecture.md`.
- `docs/02-ky-thuat/README.md` (index) nếu có.
- Mọi file khác vẫn theo write-guard.

## Ngoại lệ
- Không áp dụng khi repo chỉ chứa tài liệu/cấu hình agent, không có code ứng dụng.
