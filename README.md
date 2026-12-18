<a id="readme-top"></a>

<div align="center">

<img src="docs/assets/readme-banner.jpg" alt="CV Job Recommendation Banner" width="100%" />

<br />
<br />

# 🎯 CV Job Recommendation

**Website Tuyển Dụng & Gợi Ý Việc Làm Thông Minh Dựa Trên CV**

*Đọc hiểu CV tự động bằng NLP • Tìm kiếm vector 384 chiều (`pgvector`) • Gợi ý Top-10 việc làm minh bạch kèm kỹ năng khớp & thiếu*

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring_Boot-3.5.16-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot" />
  <img src="https://img.shields.io/badge/React-19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB" alt="React 19" />
  <img src="https://img.shields.io/badge/TypeScript-7.0-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/Tailwind_CSS-v4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white" alt="Tailwind CSS" />
  <img src="https://img.shields.io/badge/FastAPI-Python-009688?style=for-the-badge&logo=fastapi&logoColor=white" alt="FastAPI" />
  <img src="https://img.shields.io/badge/PostgreSQL-17_%2B_pgvector-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 17" />
</p>

<p align="center">
  <img src="https://img.shields.io/badge/CV_Skill_Extraction_F1-98.01%25-10B981?style=flat-square" alt="F1 98.01%" />
  <img src="https://img.shields.io/badge/Precision@10-91.48%25-3B82F6?style=flat-square" alt="Precision@10 91.48%" />
  <img src="https://img.shields.io/badge/NDCG@10-86.21%25-8B5CF6?style=flat-square" alt="NDCG@10 86.21%" />
  <img src="https://img.shields.io/badge/Recommendation_Latency-22.9ms_warm-F59E0B?style=flat-square" alt="Latency 22.9ms" />
</p>

<p align="center">
  <a href="#-giới-thiệu-về-trang-web">Giới thiệu</a> •
  <a href="#-giao-diện--trải-nghiệm">Giao diện</a> •
  <a href="#-tính-năng-nổi-bật">Tính năng</a> •
  <a href="#-kiến-trúc-hệ-thống">Kiến trúc</a> •
  <a href="#-động-cơ-ai--kết-quả-thực-nghiệm">AI & Thực nghiệm</a> •
  <a href="#-cài-đặt--chạy-local">Cài đặt</a> •
  <a href="#-tài-liệu-dự-án">Tài liệu</a>
</p>

</div>

---

## 🌐 Giới thiệu về trang web

Tìm việc làm trên các cổng tuyển dụng truyền thống thường mất rất nhiều thời gian: ứng viên phải tự lọc qua hàng trăm tin đăng mà không rõ mình phù hợp ở mức nào, trong khi nhà tuyển dụng lại quá tải khi sàng lọc thủ công hàng chục hồ sơ mỗi ngày.

**CV Job Recommendation** được xây dựng để giải quyết trực diện bài toán đó. Thay vì chỉ tìm kiếm theo từ khóa rời rạc, trang web ứng dụng **Xử lý ngôn ngữ tự nhiên (NLP)** và **Tìm kiếm vector ngữ nghĩa (`pgvector`)** để biến chính **CV của ứng viên** thành trung tâm kết nối:

1. **📄 Tải CV lên trong vài giây**: Hỗ trợ định dạng **PDF** và **DOCX** (cả tiếng Việt lẫn tiếng Anh). Hệ thống tự động trích xuất kỹ năng, kinh nghiệm và học vấn có cấu trúc để ứng viên rà soát và xác nhận.
2. **🧠 AI chấm điểm & giải thích minh bạch**: Tự động gợi ý **Top-10 việc làm phù hợp nhất** (ngưỡng tương thích ≥ 40%) kèm **điểm tương thích (%)**, **danh sách kỹ năng đã khớp** và **kỹ năng còn thiếu** — không còn là "hộp đen".
3. **🤝 Kết nối hai chiều thông minh**: Nhà tuyển dụng nhận ngay bảng xếp hạng hồ sơ ứng tuyển theo điểm tương thích và danh sách ứng viên gợi ý phù hợp với từng tin đăng.

<br />

<table>
  <tr>
    <td width="33%" valign="top">
      <h4 align="center">👤 Dành cho Ứng viên</h4>
      <p>Chỉ cần tải CV lên một lần để nhận gợi ý việc làm cá nhân hóa, theo dõi trạng thái ứng tuyển theo thời gian thực và chủ động kiểm soát quyền riêng tư dữ liệu cá nhân.</p>
    </td>
    <td width="33%" valign="top">
      <h4 align="center">🏢 Dành cho Nhà tuyển dụng</h4>
      <p>Đăng tin nhanh, tiếp cận ngay các ứng viên có mức độ phù hợp cao nhất, quản lý quy trình tuyển dụng theo trạng thái rõ ràng và tự động gửi thông báo qua email.</p>
    </td>
    <td width="33%" valign="top">
      <h4 align="center">🛡️ Dành cho Quản trị viên</h4>
      <p>Kiểm duyệt tin tuyển dụng đảm bảo chất lượng, quản lý người dùng, mở rộng từ điển kỹ năng & bí danh (<code>aliases</code>) cho AI và theo dõi số liệu vận hành trực quan.</p>
    </td>
  </tr>
</table>

---

## 🖼️ Giao diện & Trải nghiệm

Giao diện web gồm **13 màn hình responsive** tối ưu cho cả Desktop, Tablet và Mobile:

<table>
  <tr>
    <td width="50%" align="center">
      <img src="hinh5/h5_8_wf_m01.png" alt="Trang chủ và Top-10 gợi ý việc làm" width="100%" />
      <br />
      <sub><b>M-01 • Trang chủ tìm kiếm & Top-10 việc làm gợi ý</b><br />Hiển thị điểm tương thích (%), kỹ năng khớp và kỹ năng còn thiếu.</sub>
    </td>
    <td width="50%" align="center">
      <img src="hinh5/h5_10_wf_m03.png" alt="Quản lý CV và xác nhận trích xuất" width="100%" />
      <br />
      <sub><b>M-03 • Quản lý CV & Xác nhận hồ sơ trích xuất</b><br />Lưu tối đa 5 CV, rà soát và chỉnh sửa dữ liệu AI trích xuất trước khi gợi ý.</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center">
      <img src="hinh5/h5_12_wf_mn2.png" alt="Quản lý tin và hồ sơ ứng tuyển" width="100%" />
      <br />
      <sub><b>M-N2 • Quản lý tin & Sàng lọc hồ sơ (Nhà tuyển dụng)</b><br />Xếp hạng hồ sơ theo snapshot điểm tương thích và cập nhật trạng thái tức thì.</sub>
    </td>
    <td width="50%" align="center">
      <img src="hinh5/h5_15_wf_ma2.png" alt="Bảng điều khiển quản trị viên" width="100%" />
      <br />
      <sub><b>M-A2 • Thống kê, Quản lý tài khoản & Danh mục (Admin)</b><br />Theo dõi chỉ số tổng quan, khóa/mở tài khoản và quản trị từ điển kỹ năng.</sub>
    </td>
  </tr>
</table>

---

## ✨ Tính năng nổi bật

| Phân hệ | Chức năng chi tiết |
|---|---|
| **Khách (Guest)** | Tìm kiếm & lọc đa tiêu chí (ngành nghề, địa điểm, hình thức làm việc, mức lương); xem chi tiết tin & việc làm tương tự; đăng ký, xác thực email, đăng nhập và đặt lại mật khẩu. |
| **Ứng viên (`CANDIDATE`)** | Quản lý hồ sơ & bật/tắt hiển thị; tải tối đa 5 CV (PDF/DOCX, ≤ 5 MB); trích xuất CV bất đồng bộ & xác nhận hồ sơ; xem **Top-10 gợi ý**, lưu tin, bỏ qua tin; ứng tuyển (lưu snapshot điểm/kỹ năng), theo dõi & rút hồ sơ; thông báo in-app & email; rút đồng ý dữ liệu cá nhân theo Nghị định 13/2023/NĐ-CP. |
| **Nhà tuyển dụng (`EMPLOYER`)** | Quản lý hồ sơ công ty; soạn thảo, chỉnh sửa, gửi duyệt và đóng tin; xử lý hồ sơ ứng tuyển theo ma trận trạng thái (chống xung đột cập nhật đồng thời); xem **ứng viên gợi ý** cho từng tin; nhận thông báo khi ứng viên rút hồ sơ. |
| **Quản trị viên (`ADMIN`)** | Kiểm duyệt (duyệt / từ chối kèm lý do) tin tuyển dụng; khóa/mở khóa tài khoản (chặn tự khóa); CRUD danh mục ngành nghề và từ điển kỹ năng kèm `aliases`; bảng thống kê tổng quan. |

> [!TIP]
> **An toàn & Vận hành tự động tích hợp sẵn:**
> - **Bảo mật**: JWT Access Token (60 phút) + Refresh Token xoay vòng băm SHA-256 (30 ngày); kiểm tra trạng thái tài khoản (`LOCKED`) trên từng request; token nội bộ `X-Service-Token` giữa Backend và AI Service.
> - **Chống lạm dụng**: Sliding Window Rate Limiter bảo vệ đăng nhập, quên mật khẩu và endpoint gợi ý AI (trả về `429 Too Many Requests` + `Retry-After`).
> - **Tác vụ nền (`@Scheduled`)**: Tự động đóng tin hết hạn, tự động retry phân tích AI cho tin chưa có vector, và tự động dọn tệp CV vật lý đã xóa mềm quá 30 ngày.

---

## 🏗 Kiến trúc hệ thống

Hệ thống tuân thủ kiến trúc **3 lớp dịch vụ + 1 cơ sở dữ liệu**. Dịch vụ AI hoạt động hoàn toàn **stateless** và không truy cập trực tiếp CSDL, đảm bảo tách biệt trách nhiệm và dễ mở rộng.

```mermaid
flowchart LR
    User(["👤 Trình duyệt\nDesktop / Mobile"])
    FE["⚛️ Frontend\nReact 19 • Vite 8 • Tailwind v4\n:5173"]
    BE["☕ Backend API\nSpring Boot 3.5 (Java 17)\nSecurity • JPA • Flyway • Async\n:8080"]
    AI["🤖 AI Service (Stateless)\nFastAPI • MiniLM-L12-v2\nPyMuPDF • pdfplumber • python-docx\n:8000"]
    DB[("🐘 PostgreSQL 17\n+ pgvector (384-dim, HNSW)\n16 bảng • 14 ENUM\n:5432")]
    SMTP["📧 SMTP Mail\nSpring Mail / SendGrid"]

    User --> FE
    FE -- "/api (JWT Bearer)" --> BE
    BE -- "/internal/v1/* (X-Service-Token)" --> AI
    BE -- "JDBC / JPA / pgvector" --> DB
    BE -- "@Async Email" --> SMTP
```

<details>
<summary>📐 <b>Xem thêm sơ đồ kiến trúc chi tiết & luồng tuần tự gợi ý (Sequence Diagram)</b></summary>
<br />
<p align="center">
  <img src="hinh5/h5_16_kien_truc.png" alt="Sơ đồ kiến trúc chi tiết Backend và AI modules" width="90%" />
  <br />
  <sub><i>Kiến trúc chi tiết giữa ứng dụng web trung tâm và các module AI nội bộ</i></sub>
</p>
<br />
<p align="center">
  <img src="hinh5/h5_18_seq_goiy.png" alt="Sequence diagram luồng gợi ý việc làm" width="85%" />
  <br />
  <sub><i>Luồng tuần tự gợi ý việc làm và ứng tuyển (UC-10, UC-11)</i></sub>
</p>
</details>

---

## 🤖 Động cơ AI & Kết quả thực nghiệm

### Quy trình xử lý & Chấm điểm lai (Hybrid Scoring)

```text
CV (PDF / DOCX) ──▶ Trích xuất NLP + Chuẩn hóa 106 kỹ năng & aliases
                         │
                         ▼
             Vector 384 chiều (paraphrase-multilingual-MiniLM-L12-v2)
                         │
                         ▼
       Truy hồi Top-30 bằng pgvector HNSW (cosine distance <=>)
                         │
                         ▼
   Điểm lai = 0.60 × Semantic + 0.40 × SkillCoverage + Hiệu chỉnh Lương/Địa điểm
                         │
                         ▼
     Re-ranking hành vi (SKIP -10, SAVE/APPLY +2..3) ──▶ Top-10 (≥ 40%)
```

### Số liệu đo thực nghiệm (27 CV PDF thật × 80 tin tuyển dụng = 2.160 cặp)

| Hạng mục đánh giá | Kết quả đo được | Mục tiêu / Ghi chú |
|---|---|---|
| **Trích xuất kỹ năng (khớp danh mục, micro)** | **F1 = 0.9801** (`P: 0.9877` · `R: 0.9726`) | Vượt mục tiêu `NFR-03` (≥ 80%) |
| **Xếp hạng Top-10 (`0.60 / 0.40 / 0.00`)** | **Precision@10 = 0.9148** · **NDCG@10 = 0.8621** | Tăng mạnh so với bộ mặc định cũ (`P@10 = 0.7296`) |
| **Độ trễ E2E gợi ý việc làm** | **Cold: 65.5 ms** · **Warm (cache): 22.9 ms** | Đáp ứng `NFR-01` (`< 5s`) |
| **Độ trễ E2E gợi ý ứng viên & danh sách** | **72.2 ms** (gợi ý NTD) · **35.6 – 98.4 ms** (danh sách) | Đáp ứng `NFR-02` (`< 3s`) |

> [!NOTE]
> Xem chi tiết phương pháp gán nhãn, bảng quét trọng số $\alpha / \beta / \gamma$ và hướng dẫn tái lập tại [`docs/03-san-pham/danh-gia-ai-thuc-nghiem.md`](docs/03-san-pham/danh-gia-ai-thuc-nghiem.md).

---

## 🛠 Công nghệ sử dụng

| Lớp | Công nghệ & Thư viện chính |
|---|---|
| **Frontend** | React 19, TypeScript, Vite 8, Tailwind CSS v4, React Router v7, Lucide React, Oxlint |
| **Backend** | Java 17, Spring Boot 3.5.16, Spring Security (JWT `jjwt 0.12.7`), Spring Data JPA, Flyway (`V1`–`V7`), Spring Mail, Springdoc OpenAPI (Swagger UI) |
| **AI Service** | Python 3.10+, FastAPI, Uvicorn, `sentence-transformers` (`paraphrase-multilingual-MiniLM-L12-v2`), PyMuPDF, pdfplumber, python-docx, Pytest |
| **Cơ sở dữ liệu** | PostgreSQL 17 (local), `pgvector` (`vector(384)`, 2 chỉ mục HNSW), `pgcrypto` |

---

## 📁 Cấu trúc thư mục

```text
cv-job-recommendation/
├── ai-service/          # Dịch vụ AI FastAPI (trích xuất CV/tin, embedding, chấm điểm lai, thực nghiệm)
├── backend/             # Spring Boot 3 REST API (8 miền nghiệp vụ, Flyway V1–V7, tests)
├── frontend/            # Ứng dụng Web React 19 + TypeScript + Tailwind CSS v4 (13 màn hình)
├── db/                  # Script khởi tạo PostgreSQL 17 local, cài pgvector & dữ liệu mẫu
├── docs/                # Tài liệu dự án (nghiệp vụ, kiến trúc, roadmap, thực nghiệm AI, runbook)
├── hinh5/               # Sơ đồ kiến trúc, sequence diagram và minh họa giao diện
├── .env.example         # Mẫu biến môi trường cho toàn hệ thống
├── run-all.ps1          # Script khởi động đồng bộ DB + AI + Backend + Frontend (Windows)
├── stop-all.ps1         # Script dừng sạch toàn bộ tiến trình local
├── seed-cv-27.ps1       # Script nạp 27 CV PDF mẫu qua API thật
└── seed-tin-40.ps1      # Script nạp 40 tin tuyển dụng mẫu qua API thật
```

---

## 🚀 Cài đặt & Chạy local

Dự án chạy trực tiếp trên máy local (**không yêu cầu Docker**), tích hợp sẵn bộ script tự động cho **Windows PowerShell 5.1**.

### 1. Điều kiện tiên quyết
- **Java 17** (JDK 17+) • **Node.js 18+** • **Python 3.10+** • **PostgreSQL 17** (service `postgresql-x64-17`, cổng `5432`)

### 2. Clone & cấu hình biến môi trường
```powershell
git clone https://github.com/vatloncungcode14012005/cv-job-recommendation.git
cd cv-job-recommendation

Copy-Item .env.example .env
```
Chỉnh sửa `.env` với các giá trị bí mật (`DB_PASSWORD`, `ADMIN_PASSWORD`, `JWT_SECRET` ≥ 32 ký tự, `SERVICE_TOKEN` ≥ 32 ký tự). Mặc định `MAIL_ENABLED=false` để link xác thực email được ghi vào `logs/api.out.log`.

### 3. Khởi tạo CSDL & cài đặt dependencies
```powershell
# 1. Tạo role và database tuyen_dung
powershell -ExecutionPolicy Bypass -File .\db\setup-local-db.ps1

# 2. Cài đặt & bật extension pgvector (chạy bằng PowerShell quyền Administrator)
.\db\install-pgvector.ps1

# 3. Cài đặt môi trường Python cho AI Service
cd ai-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
cd ..

# 4. Cài đặt thư viện Frontend
cd frontend
npm install
cd ..
```

### 4. Khởi chạy toàn bộ hệ thống chỉ với 1 lệnh
```powershell
.\run-all.ps1
```
*(Nếu bị chặn policy: `powershell -NoProfile -ExecutionPolicy Bypass -File .\run-all.ps1`)*

| Thành phần | Địa chỉ truy cập | Kiểm tra trạng thái |
|---|---|---|
| **Web Frontend** | `http://localhost:5173` | Giao diện người dùng chính |
| **Backend API** | `http://localhost:8080/actuator/health` | `status: UP` |
| **Swagger UI (OpenAPI)** | `http://localhost:8080/swagger-ui.html` | Tài liệu & thử nghiệm API |
| **AI Service** | `http://localhost:8000/health` | `status: ok` |

**Dừng hệ thống:**
```powershell
.\stop-all.ps1          # Dừng AI, Backend, Frontend (giữ PostgreSQL)
.\stop-all.ps1 -StopDb  # Dừng cả PostgreSQL
```

<details>
<summary>🧪 <b>Nạp dữ liệu mẫu, chạy kiểm thử (Test) & tái lập thực nghiệm AI</b></summary>

#### Nạp dữ liệu demo qua API thật (khi hệ thống đang chạy)
```powershell
.\seed-cv-27.ps1 -Reset    # Tạo cv01..cv27@test.local, tải 27 CV PDF, trích xuất & xác nhận
.\seed-tin-40.ps1 -Reset   # Tạo ntd01..ntd04@test.local, duyệt 40 tin mẫu & đo gợi ý
```

#### Chạy kiểm thử tự động
```powershell
# Backend (JUnit / Spring Boot Test)
cd backend; .\mvnw.cmd test

# AI Service (Pytest)
cd ..\ai-service; .\.venv\Scripts\python.exe -m pytest

# Frontend (Lint & Production Build)
cd ..\frontend; npm run lint; npm run build
```

#### Tái lập bộ đánh giá AI (F1, Precision@10, NDCG@10)
```powershell
cd ai-service
.\.venv\Scripts\python.exe experiment/prepare_cv.py
.\.venv\Scripts\python.exe experiment/build_gold.py
.\.venv\Scripts\python.exe experiment/build_dataset.py
.\.venv\Scripts\python.exe experiment/run_eval.py
```

</details>

---

## 📚 Tài liệu dự án

| Tài liệu | Nội dung |
|---|---|
| [`docs/README.md`](docs/README.md) | Mục lục tổng hợp tài liệu dự án |
| [`docs/02-ky-thuat/business-flows.md`](docs/02-ky-thuat/business-flows.md) | 15 quy trình nghiệp vụ cốt lõi (`QT-01` → `QT-15`) |
| [`docs/02-ky-thuat/architecture.md`](docs/02-ky-thuat/architecture.md) | Kiến trúc hệ thống chi tiết (CSDL, API, bảo mật, vận hành) |
| [`docs/03-san-pham/danh-gia-ai-thuc-nghiem.md`](docs/03-san-pham/danh-gia-ai-thuc-nghiem.md) | Báo cáo đánh giá AI thực nghiệm (F1, P@10, NDCG@10, quét trọng số) |
| [`docs/03-san-pham/roadmap.md`](docs/03-san-pham/roadmap.md) | Lộ trình phát triển và tiến độ milestone (`M0`–`M49`) |
| [`docs/04-van-hanh/runbook-db.md`](docs/04-van-hanh/runbook-db.md) | Hướng dẫn khởi tạo PostgreSQL 17 + `pgvector` |
| [`docs/04-van-hanh/runbook-local.md`](docs/04-van-hanh/runbook-local.md) | Hướng dẫn chạy local, kiểm tra health check & xử lý sự cố |

---

<div align="center">
  <p><sub>Phát triển cho đồ án hệ thống tuyển dụng thông minh ứng dụng AI & Vector Search.</sub></p>
  <a href="#readme-top">⬆️ Về đầu trang</a>
</div>
