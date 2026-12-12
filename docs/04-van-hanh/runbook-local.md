# Runbook — Chạy toàn bộ hệ thống local (không Docker)

> Cập nhật: 2026-12-03 · Phạm vi: M47 · Áp dụng cho Windows PowerShell 5.1

Tài liệu này hướng dẫn chạy đồng thời PostgreSQL 17, ai-service, backend API và frontend web
trên máy local. Dự án **không dùng Docker**.

## 1. Thành phần và cổng

| Thành phần | Cổng | Địa chỉ kiểm tra |
|---|---:|---|
| PostgreSQL 17 | 5432 | TCP `localhost:5432` |
| ai-service (FastAPI/uvicorn) | 8000 | `http://localhost:8000/health` |
| backend API (Spring Boot) | 8080 | `http://localhost:8080/actuator/health` |
| frontend web (Vite) | 5173 | `http://localhost:5173/` |

## 2. Điều kiện tiên quyết

- Đã cài PostgreSQL 17 local, service thường tên `postgresql-x64-17`.
- Đã tạo CSDL và bật pgvector theo `docs/04-van-hanh/runbook-db.md`.
- Đã có file `.env` ở thư mục gốc (từ `.env.example`), gồm `DB_*`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.
- Đã tạo virtualenv cho AI service:

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
cd ..
```

- Đã cài dependency frontend:

```powershell
cd frontend
npm install
cd ..
```

- Có `backend\mvnw.cmd` (đã có trong repo).

## 3. Chạy toàn bộ hệ thống

Từ thư mục gốc repo:

```powershell
.\run-all.ps1
```

Script sẽ:

1. Nạp biến môi trường từ `.env`.
2. Kiểm tra port `8000`, `8080`, `5173` đang trống.
3. Khởi động service PostgreSQL nếu đang dừng (cần PowerShell Administrator).
4. Chạy `ai-service\run-local.ps1`, `backend\run-local.ps1` và `npm run dev`.
5. Chờ các endpoint health trả về thành công rồi in địa chỉ truy cập.
6. Ghi log vào thư mục `logs\` và PID vào `logs\pids.json`.

Nếu PowerShell chặn script, chạy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\run-all.ps1
```

## 4. Kiểm tra sau khi chạy

```powershell
Invoke-RestMethod http://localhost:8000/health
Invoke-RestMethod http://localhost:8080/actuator/health
Invoke-WebRequest http://localhost:5173/ -UseBasicParsing
```

Kỳ vọng:

- ai-service trả `status = ok`.
- backend trả `status = UP`.
- frontend trả HTTP 200.
- Mở `http://localhost:5173/` trên trình duyệt.

Lần chạy đầu tiên, backend sẽ chạy Flyway `V1` → `V4`, seed danh mục và tài khoản admin
theo `ADMIN_EMAIL` / `ADMIN_PASSWORD` trong `.env`.

### Kiểm tra đăng ký M1

```powershell
$body = @{
  email = 'candidate1@example.com'
  password = 'MatKhau123'
  confirmPassword = 'MatKhau123'
  role = 'CANDIDATE'
  consent = $true
} | ConvertTo-Json

Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/v1/auth/register `
  -ContentType 'application/json' `
  -Body $body
```

Kỳ vọng: HTTP `201`, tài khoản `UNVERIFIED`, có `consent_at`, `verify_token`, `verify_expires_at`.
Link xác thực được ghi trong `logs\api.out.log` (M1 chưa mở endpoint xác thực; endpoint này thuộc M2).

Kiểm tra nhanh trong CSDL:

```sql
SELECT email, role, status, consent_at,
       verify_token IS NOT NULL AS has_token,
       verify_expires_at
FROM tai_khoan
WHERE email = 'candidate1@example.com';
```

## 5. Dừng hệ thống

```powershell
.\stop-all.ps1
```

Script dừng các tiến trình do `run-all.ps1` khởi động (theo `logs\pids.json`) và kiểm tra lại
port `8000/8080/5173`. PostgreSQL mặc định **không** bị dừng.

Muốn dừng cả PostgreSQL:

```powershell
.\stop-all.ps1 -StopDb
```

## 6. Log và PID

| File | Nội dung |
|---|---|
| `logs\ai.out.log`, `logs\ai.err.log` | Log ai-service |
| `logs\api.out.log`, `logs\api.err.log` | Log backend API |
| `logs\web.out.log`, `logs\web.err.log` | Log frontend Vite |
| `logs\pids.json` | PID các tiến trình đang chạy |

Thư mục `logs/` đã được thêm vào `.gitignore`.

## 6.1. Tệp CV (M8)

Tệp CV lưu trong thư mục nội bộ, mặc định `backend\storage\cv` (cấu hình bằng `STORAGE_PATH`,
biến `app.storage.path`). Cấu trúc: `{profile_id}/{uuid}.pdf|docx`; cột `cv.file_path` chỉ lưu
đường dẫn tương đối. Thư mục `backend/storage/` đã nằm trong `backend/.gitignore`.

- Kiểm tra: `dir backend\storage\cv`.
- Xoá dự liệu thử: xoá bản ghi `cv` tương ứng rồi xoá thư mục `backend\storage\cv\{profile_id}`.
- Dung lượng: `spring.servlet.multipart.max-file-size=6MB` (nới 1 MB để service trả message
  tiếng Việt), giới hạn nghiệp vụ 5 MB được kiểm trong `CvService`.

## 6.2. Nạp lại 27 CV mẫu (seed-cv-27.ps1)

Script `seed-cv-27.ps1` ở thư mục gốc nạp 27 tệp PDF trong `db/data/data/cv` vào hệ thống
**qua API thật** (đăng ký → xác thực email → đăng nhập → tạo hồ sơ → tải CV → chờ trích xuất
→ xác nhận hồ sơ → xin gợi ý). Script không ghi thẳng vào CSDL.

```powershell
.\seed-cv-27.ps1 -Reset     # xoá 27 tài khoản cv01..cv27@test.local rồi nạp lại từ đầu
.\seed-cv-27.ps1            # nạp tiếp; tài khoản đã có CV thì bỏ qua
```

- Điều kiện: backend 8080, ai-service 8000 và PostgreSQL đang chạy; đã chạy `run-all.ps1`.
- Token xác thực email lấy từ `logs/api.out.log` vì `MAIL_ENABLED=false`.
- Mật khẩu chung: `Matkhau123` (tham số `-Password`).
- Giãn nhịp đăng nhập 7 giây (`-LoginGapSeconds`) để không bị rate limit 10 lần/60 giây.
- Thời gian chạy khoảng 5–8 phút cho 27 CV.
- Đường dẫn tệp được chép tạm sang tên chỉ có ASCII trước khi tải lên, vì PowerShell 5.1
  truyền tham số cho `curl.exe` theo bảng mã ANSI nên tên tệp tiếng Việt bị hỏng.
- Kết quả mong đợi: 27 tài khoản, 27 hồ sơ `CONFIRMED`, 27 CV `DONE`, mỗi hồ sơ có gợi ý.

## 6.3. Nạp 40 tin tuyển dụng mẫu (seed-tin-40.ps1)

Script `seed-tin-40.ps1` ở thư mục gốc tạo 40 tin tuyển dụng mẫu **qua API thật**:
đăng ký 4 tài khoản nhà tuyển dụng → xác thực email → đăng nhập → tạo hồ sơ công ty
→ tạo 40 tin nháp từ `danh_muc` thật (10 nhóm việc × 4 bậc) → gửi duyệt → admin duyệt
→ chờ AI phân tích tin và sinh vector → đo lại số gợi ý của 27 ứng viên `cv01..cv27`.
Script không ghi thẳng vào CSDL.

```powershell
.\seed-tin-40.ps1 -Reset        # xoá 4 tài khoản ntd01..ntd04@test.local (kèm tin của họ) rồi nạp lại
.\seed-tin-40.ps1               # nạp tiếp; nhà tuyển dụng đã đủ 10 tin thì bỏ qua
.\seed-tin-40.ps1 -SkipMeasure  # chỉ nạp tin, không đo lại gợi ý
```

- Điều kiện: backend 8080, ai-service 8000 và PostgreSQL đang chạy; đã chạy `run-all.ps1`.
- Đọc `ADMIN_EMAIL`/`ADMIN_PASSWORD` trong `.env` để duyệt tin; token xác thực email lấy từ `logs/api.out.log`.
- Mật khẩu chung cho tài khoản thử: `Matkhau123` (`-Password`).
- Giãn nhịp đăng nhập 7 giây (`-LoginGapSeconds`) để không bị rate limit 10 lần/60 giây.
- Thời gian chạy khoảng 5–7 phút cho 40 tin (gồm cả đo 27 hồ sơ).
- Kết quả mong đợi: 40 tin `APPROVED`, 40 vector tin, mỗi hồ sơ ứng viên nhận tới 10 gợi ý.

## 7. Xử lý sự cố

### Port đang bận

```powershell
Get-NetTCPConnection -LocalPort 8000,8080,5173 -State Listen
```

Chạy `.\stop-all.ps1` hoặc tắt tiến trình đang chiếm port rồi chạy lại.

### Không khởi động được PostgreSQL

- Mở PowerShell bằng **Administrator**.
- Kiểm tra tên service:

```powershell
Get-Service *postgres*
```

- Nếu service không tồn tại, cài PostgreSQL 17 local theo `runbook-db.md`.

### Thiếu `.venv` hoặc `uvicorn`

```powershell
cd ai-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

### Thiếu `node_modules`

```powershell
cd frontend
npm install
```

### Backend lỗi Flyway / kết nối CSDL

- Kiểm tra `DB_URL`, `DB_USER`, `DB_PASSWORD` trong `.env`.
- Kiểm tra PostgreSQL đang chạy và CSDL `tuyen_dung` tồn tại.
- Kiểm tra extension `vector` và `pgcrypto` đã bật:

```sql
SELECT extname FROM pg_extension WHERE extname IN ('vector', 'pgcrypto');
```

### Health check quá thời gian

Xem log tương ứng trong `logs\`. Có thể tăng thời gian chờ:

```powershell
.\run-all.ps1 -HealthTimeoutSec 180
```
