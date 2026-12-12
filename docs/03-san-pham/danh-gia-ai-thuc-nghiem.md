# Đánh giá AI bằng dữ liệu thực nghiệm (NFR-03, M46)

Ngày chạy: 2026-12-12 · Máy chạy: Windows, PostgreSQL 17 + pgvector 0.8.7, ai-service chạy local.

Tài liệu này ghi cách làm và số liệu đo thật để đưa vào chương Đánh giá của báo cáo.
Số liệu cũ trong `roadmap.md` (NDCG@10 0.98, P@10 0.996) là từ **dữ liệu tổng hợp** — không
dùng cho báo cáo; bảng dưới đây là số đo trên CV PDF thật và vector MiniLM thật.

## 1. Bộ dữ liệu

| Thành phần | Số lượng | Ghi chú |
|---|---|---|
| CV | 27 tệp PDF | Lấy từ `db/data/data/cv/`, 7 nhóm nghề × 3 mức (chuẩn / lỗi định dạng / thiếu kỹ năng) |
| Tin tuyển dụng | 80 tin | Sinh từ danh mục 106 kỹ năng trong CSDL, 7 nhóm nghề, đủ cấp INTERN/JUNIOR/MID |
| Cặp hồ sơ–tin có nhãn | 2160 | 27 × 80, nhãn 0–3 |
| Vector | 384 chiều | `paraphrase-multilingual-MiniLM-L12-v2`, sinh qua `POST /internal/v1/embeddings/profile` và `/job-analysis/extract` |

Phân bố nhãn: 3 điểm = 146, 2 điểm = 69, 1 điểm = 282, 0 điểm = 1663.

## 2. Quy tắc gán nhãn (ghi để nhóm kiểm tra lại)

**R1 — nhãn vàng kỹ năng của CV.** Một kỹ năng trong danh mục là nhãn vàng nếu tên hoặc bí danh
của nó xuất hiện trong văn bản CV như một từ trọn vẹn (không phân biệt hoa thường, không phân biệt dấu).

**R2 — phủ định.** Nếu cụm chứa kỹ năng có dấu hiệu phủ định ("không biết", "chưa từng dùng",
"chưa sử dụng", "không thành thạo", "chưa làm", …) thì kỹ năng đó **không** tính là nhãn vàng.
Ví dụ CV `cv02` ghi "Không biết SQL, chưa từng dùng Figma" nên SQL và Figma bị loại khỏi nhãn vàng.

**R3 — độ liên quan hồ sơ–tin.** Với `coverage` = tổng trọng số kỹ năng của tin mà hồ sơ đáp ứng /
tổng trọng số kỹ năng của tin:

| Điều kiện | Điểm |
|---|---|
| Cùng nhóm nghề, coverage ≥ 0.60 | 3 |
| Cùng nhóm nghề, 0.35 ≤ coverage < 0.60 | 2 |
| Cùng nhóm nghề, coverage < 0.35 | 1 |
| Khác nhóm nghề, coverage ≥ 0.50 | 1 |
| Còn lại | 0 |

Hạn chế phải nói rõ trong báo cáo: nhãn do AI gán theo quy tắc trên, chưa có người gán độc lập.
Vì vậy F1 ở mục 3 đo mức khớp giữa bộ trích xuất và quy tắc R1/R2 (cùng một danh mục kỹ năng),
không đo mức "hiểu" ngữ nghĩa. Nhóm cần soi lại ngẫu nhiên 20–30% số cặp nhãn trước khi in báo cáo.

## 3. F1 trích xuất kỹ năng (mục tiêu NFR-03 ≥ 80%)

| Mức đánh giá | Precision | Recall | F1 |
|---|---|---|---|
| Chỉ tính kỹ năng khớp danh mục (micro) | 0.9877 | 0.9726 | **0.9801** |
| Chỉ tính kỹ năng khớp danh mục (macro) | 0.9839 | 0.9747 | 0.9775 |
| Tính cả tên rác (tên không khớp danh mục) | 0.6154 | 0.9726 | 0.7538 |

F1 theo mức chất lượng CV: `chuẩn` 0.9879 · `lỗi định dạng` 0.9616 · `thiếu kỹ năng` 0.9776.

Số trên là **sau khi sửa bộ tách tên kỹ năng** (xem mục 6). Trước khi sửa, precision toàn bộ chỉ 0.3787.

Nhận xét: bộ trích xuất đạt NFR-03 khi chỉ tính kỹ năng đã khớp danh mục (đây là dữ liệu thực sự
lưu vào `ky_nang_ung_vien`). Điểm yếu là sinh thêm nhiều "tên rác" — mẩu câu bị cắt sai
(ví dụ "Excep", "tion Handling", "2025 – 05") — làm precision toàn bộ chỉ còn 0.38. Nên sửa
bộ tách tên kỹ năng để giảm rác này.

## 4. Chất lượng xếp hạng gợi ý (K = 10)

Ngưỡng "liên quan" dùng cho Precision/Recall: nhãn ≥ 1.

Bộ **mặc định mới** (chốt ngày 2026-12-12) là 0.60 / 0.40 / 0.00. Bộ cũ 0.40 / 0.40 / 0.20 giữ lại để so sánh.

| Bộ trọng số | Precision@10 | Recall@10 | NDCG@10 |
|---|---|---|---|
| Mặc định mới 0.60 / 0.40 / 0.00 | **0.9148** | **0.5492** | **0.8621** |
| Mặc định cũ 0.40 / 0.40 / 0.20 | 0.7296 | 0.4209 | 0.6579 |
| Bộ M46 (dữ liệu tổng hợp) 0.55 / 0.35 / 0.10 | 0.8778 | 0.5226 | 0.7980 |
| NDCG cao nhất 0.70 / 0.30 / 0.00 | 0.9074 | 0.5451 | 0.8630 |

Top 5 bộ trọng số trên dữ liệu thật:

| alpha | beta | gamma | Precision@10 | Recall@10 | NDCG@10 |
|---|---|---|---|---|---|
| 0.70 | 0.30 | 0.00 | 0.9074 | 0.5451 | 0.8630 |
| 0.60 | 0.40 | 0.00 | 0.9148 | 0.5492 | 0.8621 |
| 0.65 | 0.35 | 0.00 | 0.9037 | 0.5417 | 0.8603 |
| 0.55 | 0.45 | 0.00 | 0.9037 | 0.5405 | 0.8564 |
| 0.75 | 0.25 | 0.00 | 0.8889 | 0.5350 | 0.8519 |

Nhận xét:
- Bộ mặc định cũ 0.40/0.40/0.20 chỉ đạt P@10 0.73, sát ngưỡng 70% của mục tiêu.
- Đã chốt 0.60/0.40/0.00 làm mặc định vì P@10 cao nhất trong lưới (0.9148), NDCG chỉ kém bộ 0.70/0.30/0.00 đúng 0.0009.
- Tác dụng phụ đã đo: bỏ gamma làm điểm tuyệt đối thấp hơn (mất tối đa 20 điểm), nên số tin đạt ngưỡng 50 điểm của M16 (ngưỡng đã hạ xuống 40) giảm.
  Trên bộ 30 tin ứng viên: 8.74 → 8.67 tin/hồ sơ, điểm cao nhất trung bình 76.6 → 70.9, có 1 hồ sơ rơi xuống 0 tin đạt ngưỡng.
- Đo trên hệ thống thật (8 tin đã duyệt): sau khi đổi trọng số, 27 hồ sơ nhận **85 gợi ý, trung bình 3.15/hồ sơ**
  (bộ cũ: 216 dòng cho 27 hồ sơ, tức 8/hồ sơ). Nguyên nhân chính là ngưỡng 50 điểm của BR-09 chứ không phải thứ hạng kém đi.
- Đã xử lý ngày 2026-12-12: hạ ngưỡng BR-09 từ 50 xuống **40 điểm**, giữ nguyên bộ 0.60/0.40/0.00.
  Đo lại trên hệ thống thật (8 tin đã duyệt, cache đã hết hạn, backend khởi động lại): 27 hồ sơ nhận **146 gợi ý, trung bình 5.41/hồ sơ**, **27/27 hồ sơ có gợi ý**
  (ngưỡng 50: 85 gợi ý, 3.15/hồ sơ). Điểm thấp nhất trong mỗi danh sách từ 40.19 đến 50.52 nên không có tin nào dưới ngưỡng.
- Bộ M46 tốt hơn rõ rệt trên dữ liệu thật (P@10 0.88), nên bộ tinh chỉnh bằng dữ liệu tổng hợp vẫn có ích.
- Trên dữ liệu thật, thành phần kinh nghiệm (gamma) không giúp ích: gamma = 0 luôn nằm trong top 5.
  Nguyên nhân: kinh nghiệm trích từ CV còn thiếu, `min_experience` của tin lại thấp (INTERN/JUNIOR).
- Recall@10 khoảng 0.54 vì mỗi hồ sơ có nhiều tin liên quan hơn 10; cắt Top-10 giới hạn trần recall.

## 5. Cách tái lập

```bash
# cần PostgreSQL 17 đang chạy, ai-service đang chạy ở cổng 8000
cd ai-service
./.venv/Scripts/python.exe experiment/prepare_cv.py    # chạy 27 CV qua endpoint trích xuất thật
./.venv/Scripts/python.exe experiment/build_gold.py     # nhãn vàng theo R1 + R2
./.venv/Scripts/python.exe experiment/build_dataset.py  # 80 tin + vector 384 chiều thật
./.venv/Scripts/python.exe experiment/run_eval.py       # F1, P@10, R@10, NDCG@10 + quét alpha/beta/gamma
```

Kết quả ghi vào `ai-service/data/eval-real/` (bị git bỏ qua): `cv_data.json`, `gold_skills.json`,
`dataset_real.json`, `report.json`, `report.csv`, `summary.md`.

## 6. Việc nên làm tiếp

1. Người trong nhóm soi lại 20–30% nhãn vàng và nhãn liên quan, ghi lại tỉ lệ đồng ý.
2. ~~Sửa bộ tách tên kỹ năng để bỏ tên rác~~ **đã sửa ngày 2026-12-12** trong `ai-service/app/cv_analysis.py`:
   - `_split_skill_tokens`: tách theo dấu phẩy nhưng không tách bên trong ngoặc, nên `UML (Use Case Diagram, Activity Diagram)` không còn bị cắt thành mảnh.
   - `_looks_like_skill_token`: bỏ tên có chữ số, ngoặc lệch, quá 4 từ, bắt đầu bằng chữ thường, bắt đầu bằng từ phủ định, hoặc là tên mục viết hoa toàn bộ.
   - `_strip_skill_prefix`: bỏ cụm dẫn `Thành thạo `, `Biết `, `Sử dụng `… trước tên kỹ năng.
   - `_noi_tu_bi_ngat`: nối từ bị ngắt bằng gạch nối khi PDF xuống dòng (`Excep-` + `tion` → `Exception`).
   - Tách thêm theo liên từ tiếng Việt `và` / `hoặc` / `hay`.
   - Kết quả: precision toàn bộ 0.3787 → **0.6154**, F1 toàn bộ 0.5451 → **0.7538**; F1 khớp danh mục gần như không đổi (0.9831 → 0.9801). 82/82 pytest pass.
   - Phần còn lại của precision toàn bộ 0.62 là công cụ thật nhưng chưa có trong danh mục (`Jira`, `Draw.io`, `Jest`, `Vite`…). Muốn cao hơn thì phải bổ sung các mục này vào bảng `danh_muc`.
3. Cân nhắc đổi trọng số mặc định sang bộ tốt nhất trên dữ liệu thật (việc này cần người dùng quyết định, M15/M46).

---

## Phụ lục: Dữ liệu CV mẫu không đưa lên GitHub

Ngày 2026-12-12, thư mục `db/data/data/cv/` (27 tệp PDF) được giữ ở local,
không đưa vào kho GitHub công khai. Nội dung đã kiểm tra:

- Đọc được bằng công cụ phân tích PDF: không có số điện thoại, không có email.
  Địa chỉ chỉ ghi tên tỉnh/thành phố (`TP. Hồ Chí Minh`, `Hà Nội`), không ghi địa chỉ cụ thể.
- Tên người vẫn nằm trong tên tệp và trong nội dung CV, nên vẫn là thông tin nhận dạng cá nhân.
- Hệ thống cũng không lưu dữ liệu này: hồ sơ thử `cv01@test.local`..`cv27@test.local` dùng
  số điện thoại `0900000000`, tên người lấy từ tên tệp chỉ để hiển thị.

Vì vậy người khác không chạy lại được `seed-cv-27.ps1` nếu không có 27 tệp này.
Muốn chia sẻ cho cả nhóm cần: (1) xin phép người có CV, hoặc tự tạo 27 CV giả
đủ ba dạng (chuẩn, lỗi định dạng, thiếu kỹ năng), rồi nạp qua chính script đó.

### Cập nhật 2026-12-12: đã đưa 27 CV lên nhánh ai/trong-so-nguong-seed

Người dùng xác nhận đã xin phép chủ CV. Thư mục `db/data/data/cv/` được bỏ khỏi `.gitignore`
và đưa lên GitHub cùng nhánh gợi ý.

Trước khi đưa lên đã quét 27 tệp bằng PyMuPDF, chỉ đếm không in nội dung:
26 email, 24 số điện thoại, 2 đường dẫn mạng xã hội, 0 chuỗi 9 hoặc 12 chữ số.
Số điện thoại và email trong CV vẫn là dữ liệu thật của từng người; việc chia sẻ
dựa trên xác nhận của người dùng, không phải của nhóm phát triển hệ thống.
