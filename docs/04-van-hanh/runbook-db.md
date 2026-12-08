# Runbook — Khởi tạo CSDL local (PostgreSQL 17 + pgvector)

> Cập nhật: 2026-12-03 · Trạng thái: ✅ Hạ tầng local (chờ chạy thực tế)

## Yêu cầu
- **PostgreSQL 17** đã cài trên Windows, service `postgresql-x64-17` đang chạy, cổng **5432**.
- Quyền **Administrator** trên Windows để cài pgvector.
- File `.env` ở thư mục gốc (tạo từ `.env.example`).

## 1. Tạo role + database
```powershell
# 1. Tạo file biến môi trường từ mẫu (chỉnh mật khẩu nếu cần)
Copy-Item .env.example .env

# 2. Tạo role app + database tuyen_dung (hỏi mật khẩu user postgres)
powershell -ExecutionPolicy Bypass -File .\db\setup-local-db.ps1

# 3. Kiểm tra service PostgreSQL 17
Get-Service postgresql-x64-17
```

Script đọc `DB_NAME`, `DB_USER`, `DB_PASSWORD` trong `.env`, hỏi mật khẩu user `postgres`,
rồi tạo role/database nếu chưa có (chạy lại nhiều lần vẫn an toàn).

## 2. Cài pgvector cho PostgreSQL 17
Cần quyền Administrator. Cách nhanh nhất:

```powershell
# Mở PowerShell bằng quyền Administrator, chạy tại thư mục gốc dự án
.\db\install-pgvector.ps1
```

Script tự tải bản build sẵn pgvector 0.8.7 cho PostgreSQL 17 (nguồn unofficial:
https://github.com/andreiramani/pgvector_pgsql_windows/releases), copy vào thư mục
PostgreSQL, rồi hỏi mật khẩu user `postgres` để bật extension trong database.

### Cài thủ công (nếu cần)
1. Tải asset `vector.v0.8.7-pg17.zip`.
2. Giải nén và copy:
   - `lib\vector.dll` → `C:\Program Files\PostgreSQL\17\lib`
   - `share\extension\vector*` → `C:\Program Files\PostgreSQL\17\share\extension`
3. Bật extension trong database:
```powershell
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h localhost -p 5432 -U postgres -d tuyen_dung -f .\db\pgvector.sql
```

> Cách khác: build chính thức bằng Visual Studio + `nmake` theo hướng dẫn của pgvector.

## Thông tin kết nối
| Trường | Giá trị |
|---|---|
| Host | `localhost` |
| Port | `5432` |
| Database | `tuyen_dung` (biến `DB_NAME`) |
| User | `app` (biến `DB_USER`) |
| Password | (trong `.env`, biến `DB_PASSWORD`) |

## Kiểm tra nhanh
```powershell
# Vào psql (nhập mật khẩu của user app khi được hỏi)
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h localhost -p 5432 -U app -d tuyen_dung

# Trong psql:
#   SELECT version();
#   SELECT extname, extversion FROM pg_extension WHERE extname = 'vector';
```

## Chạy backend
```powershell
cd backend
.\run-local.ps1
```
`run-local.ps1` tự đọc `.env` ở thư mục gốc, nạp các biến `DB_*`, `ADMIN_*` rồi chạy `mvnw spring-boot:run`.

## Tài khoản admin seed (M49)
Sau khi Flyway chạy, migration `V2__seed_danh_muc.sql` nạp sẵn 15 ngành nghề và 106 kỹ năng
(kèm `aliases`), còn `V3__seed_tai_khoan_admin.sql` tạo tài khoản quản trị đầu tiên:

- Email lấy từ `ADMIN_EMAIL` trong `.env` (mặc định `admin@tuyendung.local`).
- Mật khẩu lấy từ `ADMIN_PASSWORD` trong `.env`, được băm BCrypt bằng `pgcrypto` trước khi lưu;
  repo và CSDL **không lưu mật khẩu thô**.
- Nếu `ADMIN_PASSWORD` trống hoặc ngắn hơn 8 ký tự, migration bỏ qua bước tạo admin.
- Đặt `ADMIN_PASSWORD` mạnh **trước lần chạy Flyway đầu tiên**; sau khi đã seed, đổi mật khẩu
  bằng chức năng đổi mật khẩu (M3) hoặc cập nhật trực tiếp `tai_khoan.password_hash`.
- Xem giá trị đang dùng trong `.env` local (file đã nằm trong `.gitignore`).

## Sửa lỗi Flyway khi khởi động
Triệu chứng: backend dừng với `Validate failed: Migrations have failed validation` và
`Migration checksum mismatch for migration version N …`. Nguyên nhân là file migration đã bị sửa
sau khi đã chạy trên CSDL local (trường hợp đã gặp: `V2__seed_danh_muc.sql` được viết lại để "nạp lại" seed).

Cách xử lý chuẩn (chỉ cập nhật checksum trong `flyway_schema_history`, **không chạy lại** migration,
không xoá dữ liệu): dùng một lớp Java tạm gọi `Flyway.configure().dataSource(<DB_*>).locations("classpath:db/migration").load().repair()`
chạy bằng `./mvnw test` với biến môi trường từ `.env`, hoặc dùng `flyway repair` của CLI nếu đã cài.
Sau khi repair, `flyway validate` phải pass; kiểm lại seed `SELECT type, count(*) FROM danh_muc GROUP BY type;`
(phải còn 15 ngành, 106 kỹ năng).

**Quy tắc từ nay:** không sửa file `V1`–`V5` đã áp dụng — mọi thay đổi lược đồ/dữ liệu đi vào migration mới
(`V6__…` trở đi).

## Ghi chú
- Bước này chỉ tạo **DB rỗng**; các bảng do **Flyway migration** tạo ở bước lập trình tiếp theo, không tạo tay.
- Dự án **không dùng Docker**; `docker-compose.yml` đã được bỏ.
- Dữ liệu PostgreSQL nằm trong `C:\Program Files\PostgreSQL\17\data` do installer quản lý.
- Nếu đổi mật khẩu trong `.env`, chạy lại `db/setup-local-db.ps1` để cập nhật role.
- `DB_PASSWORD` trong `.env` là mật khẩu của user **app**; mật khẩu user `postgres` chỉ nhập khi chạy script và không lưu vào file.
