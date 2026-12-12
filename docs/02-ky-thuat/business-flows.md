# Danh mục quy trình nghiệp vụ

> Cập nhật: 2026-12-02 · Trạng thái: ⛔ Chờ duyệt · Tổng: 15 quy trình
> Nguồn: Phần 1–4 (nghiệp vụ, yêu cầu, use case). File này **chỉ mô tả nghiệp vụ, không nêu công nghệ**.

## Bảng danh mục

| Mã | Tên quy trình | Vai trò liên quan | FR | UC | Ưu tiên |
|----|---------------|-------------------|----|----|---------|
| QT-01 | Đăng ký, đăng nhập, khôi phục/đổi mật khẩu | Khách, mọi vai trò | FR-01, FR-02, FR-03 | UC-01, UC-02, UC-03 | P0 |
| QT-02 | Quản lý hồ sơ ứng viên | Ứng viên | FR-05 | UC-05 | P0 |
| QT-03 | Tải CV, trích xuất và xác nhận hồ sơ | Ứng viên | FR-06, FR-07, FR-08 | UC-06, UC-07, UC-08 | P0 |
| QT-04 | Bật/tắt hiển thị hồ sơ | Ứng viên | FR-09 | UC-09 | P1 |
| QT-05 | Tìm kiếm và lọc tin tuyển dụng | Khách, Ứng viên | FR-16 | UC-04 | P0 |
| QT-06 | Xem gợi ý việc làm | Ứng viên | FR-21, FR-22, FR-24 | UC-10 | P0 |
| QT-07 | Ứng tuyển, theo dõi và rút hồ sơ | Ứng viên | FR-17, FR-18 | UC-11, UC-12 | P0 |
| QT-08 | Đăng tin và gửi duyệt | Nhà tuyển dụng | FR-11, FR-12 | UC-15, UC-16 | P0 |
| QT-09 | Duyệt/từ chối tin và phân tích tin | Quản trị viên | FR-13, FR-15 | UC-21, UC-22 | P0 |
| QT-10 | Xử lý hồ sơ ứng tuyển | Nhà tuyển dụng | FR-10, FR-19, FR-20 | UC-17, UC-18, UC-19 | P0 |
| QT-11 | Xem ứng viên gợi ý cho tin | Nhà tuyển dụng | FR-23 | UC-20 | P1 |
| QT-12 | Ghi nhận phản hồi và lưu tin | Ứng viên | FR-25 | UC-13 | P1 |
| QT-13 | Nhận thông báo | Cả ba vai trò | FR-26 | UC-14 | P0 |
| QT-14 | Quản lý người dùng, danh mục và thống kê | Quản trị viên | FR-27, FR-28 | UC-24, UC-25 | P1 |
| QT-15 | Tự động đóng tin hết hạn | Hệ thống | FR-14 | UC-23 | P1 |

---

## QT-01 — Đăng ký, đăng nhập, khôi phục/đổi mật khẩu

**Tóm tắt:** Người dùng chọn vai trò (Ứng viên/Nhà tuyển dụng), đăng ký bằng email, xác thực email rồi đăng nhập; có thể khôi phục và đổi mật khẩu.

**Điều kiện trước:** Người dùng chưa có tài khoản (đăng ký) hoặc đã có tài khoản (đăng nhập).
**Điều kiện sau:** Tài khoản ở trạng thái Hoạt động, người dùng được cấp phiên đăng nhập theo vai trò.

### Luồng chính — Đăng ký
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Khách | Chọn vai trò, nhập email, mật khẩu, nhắc lại mật khẩu, tích đồng ý xử lý dữ liệu | Kiểm tra định dạng email, độ mạnh mật khẩu, email chưa tồn tại, hộp đồng ý đã tích |
| 2 | Hệ thống | | Mã hoá mật khẩu, tạo tài khoản trạng thái Chưa xác thực, lưu thời điểm đồng ý, gửi email kèm token xác thực |
| 3 | Khách | Bấm liên kết xác thực trong email | Kiểm tra token, chuyển tài khoản sang Hoạt động |

### Luồng chính — Đăng nhập / Đăng xuất
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Người dùng | Nhập email + mật khẩu | So khớp mật khẩu, kiểm tra tài khoản đang Hoạt động |
| 2 | Hệ thống | | Cấp phiên đăng nhập theo vai trò, ghi nhận lần đăng nhập gần nhất |
| 3 | Người dùng | Bấm Đăng xuất | Huỷ phiên đăng nhập |

### Luồng chính — Khôi phục / Đổi mật khẩu
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Người dùng | Nhập email ở khối Quên mật khẩu | Luôn trả lời giống nhau dù email tồn tại hay không |
| 2 | Hệ thống | | Nếu email tồn tại: tạo token đặt lại, gửi email kèm liên kết có hạn |
| 3 | Người dùng | Mở liên kết, nhập mật khẩu mới | Kiểm tra token còn hạn, cập nhật mật khẩu đã băm |
| 4 | Người dùng (đã đăng nhập) | Đổi mật khẩu | Kiểm tra mật khẩu cũ, cập nhật mật khẩu mới |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Email đã được đăng ký | Từ chối tạo tài khoản | Email này đã được đăng ký. Hãy đăng nhập hoặc dùng quên mật khẩu. |
| E2 | Sai email hoặc mật khẩu | Không cấp phiên | Email hoặc mật khẩu không đúng. |
| E3 | Tài khoản chưa xác thực email | Không cho đăng nhập | Vui lòng xác thực email trước. |
| E4 | Tài khoản bị khoá | Không cho đăng nhập | Tài khoản đã bị khoá. Vui lòng liên hệ quản trị viên. |
| E5 | Chưa tích đồng ý xử lý dữ liệu | Không cho đăng ký | Vui lòng đồng ý xử lý dữ liệu cá nhân trước khi đăng ký. |

### Quy tắc nghiệp vụ
- BR-10: Mật khẩu tối thiểu 8 ký tự; tài khoản bị khoá không đăng nhập hay ứng tuyển được.
- NFR-06: Bắt buộc đồng ý xử lý dữ liệu cá nhân khi đăng ký, lưu thời điểm đồng ý.

---

## QT-02 — Quản lý hồ sơ ứng viên

**Tóm tắt:** Ứng viên tạo và cập nhật hồ sơ cá nhân làm cơ sở cho việc gợi ý việc làm.

**Điều kiện trước:** Đã đăng nhập với vai trò Ứng viên.
**Điều kiện sau:** Hồ sơ được lưu; nếu chưa có CV thì hồ sơ ở trạng thái Chưa có CV.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Mở màn hình Hồ sơ cá nhân | Hiển thị họ tên, liên hệ, vị trí/địa điểm/lương mong muốn, hình thức làm việc |
| 2 | Ứng viên | Nhập/cập nhật thông tin, bấm Lưu | Kiểm tra dữ liệu, lưu hồ sơ, đặt trạng thái Chưa có CV nếu chưa có CV |
| 3 | Hệ thống | | Đánh dấu gợi ý cần tính lại khi hồ sơ thay đổi |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Lương tối thiểu lớn hơn lương tối đa | Từ chối lưu | Mức lương tối thiểu không được lớn hơn mức lương tối đa. |
| E2 | Bỏ trống họ tên | Từ chối lưu | Vui lòng nhập họ tên. |

### Quy tắc nghiệp vụ
- FR-05: Mỗi tài khoản ứng viên có đúng một hồ sơ.

---

## QT-03 — Tải CV, trích xuất và xác nhận hồ sơ

**Tóm tắt:** Ứng viên tải CV (PDF/DOCX), hệ thống trích xuất kỹ năng/chức danh/kinh nghiệm/học vấn, ứng viên xem lại và xác nhận trước khi dùng cho gợi ý.

**Điều kiện trước:** Đã đăng nhập vai trò Ứng viên; đã tạo hồ sơ.
**Điều kiện sau:** CV được lưu; hồ sơ ở trạng thái Đã xác nhận và sẵn sàng cho gợi ý.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Chọn tải lên CV (PDF/DOCX) | Kiểm tra định dạng và dung lượng |
| 2 | Hệ thống | | Lưu tệp CV, chạy trích xuất thông tin |
| 3 | Hệ thống | | Hiển thị thông tin trích xuất điền sẵn: kỹ năng, chức danh, kinh nghiệm, học vấn |
| 4 | Ứng viên | Xem lại, sửa/bổ sung nếu cần | Đánh dấu nguồn dữ liệu (máy trích / nhập tay) |
| 5 | Ứng viên | Bấm Xác nhận hồ sơ | Lưu hồ sơ Đã xác nhận, chạy lại gợi ý |

### Luồng thay thế
| Mã | Tình huống | Hệ thống xử lý |
|---|---|---|
| A1 | Ứng viên thay CV, xoá CV hoặc đặt CV chính | Cập nhật danh sách CV; CV chính duy nhất trong các CV chưa xoá |
| A2 | Ứng viên nhập tay thêm mục máy không trích được | Lưu dữ liệu nguồn nhập tay |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | File sai định dạng hoặc quá dung lượng | Từ chối tải lên | Chỉ nhận tệp PDF hoặc DOCX, dung lượng tối đa 5 MB. |
| E2 | CV là ảnh scan, không đọc được văn bản | Báo không trích xuất được, cho nhập tay | Không đọc được văn bản trong CV. Vui lòng nhập tay thông tin. |
| E3 | CV ngôn ngữ ngoài tiếng Việt/Anh | Báo chưa hỗ trợ, cho nhập tay | CV không thuộc tiếng Việt hoặc tiếng Anh nên chưa hỗ trợ trích xuất. |
| E4 | Tải lên trùng một CV | Cảnh báo trùng | Tệp này đã được tải lên trước đó. Bạn có muốn thay bản cũ? |
| E5 | Đã có 5 CV | Không nhận thêm | Bạn đã có 5 CV. Hãy xoá bớt trước khi thêm CV mới. |
| E6 | Xác nhận hồ sơ không có kỹ năng nào | Không cho xác nhận | Cần ít nhất một kỹ năng để tính điểm phù hợp. |

### Quy tắc nghiệp vụ
- BR-01: Tối đa 5 CV, đúng 1 CV chính.
- BR-02: Chỉ nhận PDF/DOCX, tối đa 5 MB.
- BR-03: Chỉ gợi ý khi hồ sơ đã được xác nhận.

---

## QT-04 — Bật/tắt hiển thị hồ sơ

**Tóm tắt:** Ứng viên quyết định có cho nhà tuyển dụng xem hồ sơ hay không.

**Điều kiện trước:** Đã đăng nhập vai trò Ứng viên.
**Điều kiện sau:** Cờ hiển thị hồ sơ được cập nhật; khi tắt, hồ sơ biến khỏi danh sách ứng viên gợi ý của nhà tuyển dụng.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Gạt công tắc "Cho nhà tuyển dụng xem hồ sơ" | Lưu ngay, không cần bấm Lưu |
| 2 | Hệ thống | | Bật: hồ sơ xuất hiện trong danh sách gợi ý; Tắt: ẩn khỏi nhà tuyển dụng |

### Quy tắc nghiệp vụ
- BR-05: Nhà tuyển dụng chỉ xem CV/hồ sơ của ứng viên đã ứng tuyển vào tin của mình hoặc đang bật hiển thị.

---

## QT-05 — Tìm kiếm và lọc tin tuyển dụng

**Tóm tắt:** Khách và ứng viên tìm/lọc các tin tuyển dụng đã duyệt và còn hạn.

**Điều kiện trước:** Không bắt buộc đăng nhập.
**Điều kiện sau:** Danh sách tin phù hợp bộ lọc được hiển thị.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Khách/Ứng viên | Nhập từ khoá, chọn ngành nghề, địa điểm, mức lương | Lọc tin đã duyệt, còn hạn |
| 2 | Hệ thống | | Trả danh sách tin kèm phân trang |
| 3 | Khách/Ứng viên | Mở một tin | Hiển thị chi tiết; nếu đã đăng nhập thì kèm điểm phù hợp |

### Quy tắc nghiệp vụ
- BR-04: Chỉ tin đã duyệt mới hiển thị công khai.
- BR-07: Tin tự đóng khi hết hạn nộp.

---

## QT-06 — Xem gợi ý việc làm

**Tóm tắt:** Ứng viên nhận Top-10 việc làm phù hợp với CV đã xác nhận, kèm điểm và kỹ năng khớp/còn thiếu.

**Điều kiện trước:** Đã đăng nhập, có hồ sơ đã xác nhận.
**Điều kiện sau:** Danh sách gợi ý được hiển thị; hành vi của ứng viên được ghi nhận (QT-12).

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Hệ thống | | Lấy hồ sơ đã xác nhận của ứng viên |
| 2 | Hệ thống | | Loại tin không đủ điều kiện (chưa duyệt/đã đóng, đã ứng tuyển, không khớp địa điểm/hình thức nếu chọn cứng) |
| 3 | Hệ thống | | Tính điểm phù hợp theo nội dung CV, kỹ năng, kinh nghiệm |
| 4 | Hệ thống | | Lấy Top-10 tin giảm dần theo điểm, chỉ hiển thị tin từ 40% trở lên |
| 5 | Hệ thống | | Hiển thị từng tin kèm điểm, kỹ năng khớp và kỹ năng còn thiếu |
| 6 | Ứng viên | Mở tin để xem/ứng tuyển | Ghi nhận hành vi xem |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Chưa có CV hoặc chưa xác nhận hồ sơ | Hiện tin mới và tin nhiều người xem | Bạn cần xác nhận hồ sơ để nhận gợi ý phù hợp. |
| E2 | Không có tin đạt ngưỡng 40% | Hiện tin gần nhất và nêu kỹ năng nên bổ sung | Chưa có tin đạt 40% phù hợp. Gợi ý bổ sung kỹ năng: … |

### Quy tắc nghiệp vụ
- BR-03: Chỉ gợi ý khi hồ sơ đã xác nhận.
- BR-04: Chỉ tin đã duyệt được đưa vào gợi ý.
- BR-09: Chỉ hiển thị gợi ý có điểm từ 40% trở lên (hạ từ 50% ngày 2026-12-12 sau khi đổi trọng số 0.60/0.40/0.00, để vẫn đủ Top-10).
- FR-24: Gợi ý được cập nhật khi CV đổi hoặc có tin mới được duyệt.

---

## QT-07 — Ứng tuyển, theo dõi và rút hồ sơ

**Tóm tắt:** Ứng viên ứng tuyển bằng CV đã chọn, theo dõi trạng thái và rút hồ sơ khi cần.

**Điều kiện trước:** Đã đăng nhập, tài khoản Hoạt động, có ít nhất một CV; tin Đã duyệt và còn hạn.
**Điều kiện sau:** Hồ sơ ứng tuyển ở trạng thái Đã nộp, hiện trong danh sách của nhà tuyển dụng.

### Luồng chính — Ứng tuyển
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Mở tin, xem điểm phù hợp và kỹ năng còn thiếu | Hiển thị chi tiết |
| 2 | Ứng viên | Bấm Ứng tuyển, chọn CV, có thể kèm thư giới thiệu | Kiểm tra chưa ứng tuyển tin này, tin còn hạn |
| 3 | Hệ thống | | Lưu hồ sơ ứng tuyển trạng thái Đã nộp, chốt điểm và kỹ năng khớp/thiếu tại thời điểm nộp |

### Luồng chính — Theo dõi / Rút
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Mở Hồ sơ đã nộp | Hiển thị danh sách kèm nhãn trạng thái (Đã nộp, Đã xem, Mời phỏng vấn, Từ chối, Đã nhận, Đã rút) |
| 2 | Ứng viên | Bấm Rút hồ sơ, xác nhận | Chuyển trạng thái Đã rút; nút ẩn khi hồ sơ đã kết thúc |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Đã ứng tuyển tin này | Chặn nộp trùng | Bạn đã ứng tuyển tin này. |
| E2 | Tin bị đóng khi đang xem | Không cho nộp | Tin đã đóng nên không thể ứng tuyển. |
| E3 | Ứng viên đã rút và tin còn hạn | Cho nộp lại | (không chặn) |

### Quy tắc nghiệp vụ
- BR-08: Mỗi ứng viên chỉ ứng tuyển một lần cho mỗi tin; sau khi rút có thể nộp lại khi tin còn hạn.
- BR-10: Tài khoản bị khoá không ứng tuyển được.

---

## QT-08 — Đăng tin và gửi duyệt

**Tóm tắt:** Nhà tuyển dụng khai hồ sơ công ty, soạn tin, lưu nháp, gửi duyệt; có thể đóng tin sớm.

**Điều kiện trước:** Đã đăng nhập vai trò Nhà tuyển dụng; có hồ sơ công ty.
**Điều kiện sau:** Tin ở trạng thái Chờ duyệt, hoặc Đã đóng nếu đóng sớm.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Nhà tuyển dụng | Khai/cập nhật hồ sơ công ty | Lưu hồ sơ công ty gắn 1–1 với tài khoản |
| 2 | Nhà tuyển dụng | Soạn tin, lưu nháp | Lưu tin trạng thái Nháp |
| 3 | Nhà tuyển dụng | Bấm Gửi duyệt | Kiểm tra trường bắt buộc, chuyển tin sang Chờ duyệt |
| 4 | Nhà tuyển dụng | Đọc lý do nếu bị từ chối, sửa, gửi lại | Cho sửa tin Bị từ chối và gửi lại |
| 5 | Nhà tuyển dụng | Đóng tin sớm (tin đã duyệt) | Chuyển tin sang Đã đóng, dừng nhận hồ sơ, loại khỏi gợi ý |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Thiếu chức danh/mô tả/kỹ năng | Không cho gửi duyệt | Vui lòng nhập chức danh, mô tả và ít nhất một yêu cầu kỹ năng. |
| E2 | Chưa có hồ sơ công ty | Không cho gửi duyệt | Vui lòng hoàn thiện hồ sơ công ty trước khi đăng tin. |
| E3 | Tin bị từ chối | Cho sửa và gửi lại | Tin bị từ chối. Lý do: … |

### Quy tắc nghiệp vụ
- BR-04: Tin phải được quản trị viên duyệt mới hiển thị.
- BR-06: Tin bị từ chối phải có lý do; nhà tuyển dụng được sửa và gửi lại.
- BR-07: Tin tự đóng khi hết hạn nộp; mặc định 30 ngày kể từ ngày duyệt.

---

## QT-09 — Duyệt/từ chối tin và phân tích tin

**Tóm tắt:** Quản trị viên duyệt hoặc từ chối tin chờ duyệt; tin được duyệt thì được trích yêu cầu kỹ năng và đưa vào gợi ý.

**Điều kiện trước:** Đã đăng nhập vai trò Quản trị viên; tin ở trạng thái Chờ duyệt.
**Điều kiện sau:** Tin ở trạng thái Đã duyệt (đã phân tích) hoặc Bị từ chối (kèm lý do).

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Quản trị viên | Mở danh sách tin Chờ duyệt, xem nội dung | Lọc tin Chờ duyệt, sắp theo ngày gửi |
| 2 | Quản trị viên | Chọn Duyệt | Chuyển tin sang Đã duyệt, đặt hạn nộp mặc định ngày duyệt + 30 |
| 3 | Hệ thống | | Trích yêu cầu kỹ năng, kinh nghiệm, cấp bậc của tin; đưa tin vào tập gợi ý |
| 4 | Quản trị viên | Chọn Từ chối | Bắt buộc nhập lý do, chuyển tin sang Bị từ chối |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Tin mô tả quá ngắn/thiếu yêu cầu kỹ năng | Cảnh báo để quản trị viên quyết định; nếu không đạt thì từ chối kèm lý do | Vui lòng nhập lý do từ chối. |
| E2 | Từ chối mà không nhập lý do | Không cho xác nhận | Vui lòng nhập lý do từ chối. |
| E3 | Duyệt/từ chối tin không ở Chờ duyệt | Từ chối thao tác | Tin không ở trạng thái chờ duyệt. |

### Quy tắc nghiệp vụ
- BR-04: Chỉ tin đã duyệt mới hiển thị và được đưa vào gợi ý.
- BR-06: Tin bị từ chối phải có lý do.
- BR-07: Hạn nộp mặc định 30 ngày kể từ ngày duyệt.

---

## QT-10 — Xử lý hồ sơ ứng tuyển

**Tóm tắt:** Nhà tuyển dụng xem danh sách hồ sơ ứng tuyển xếp theo điểm phù hợp, mở hồ sơ/CV và cập nhật trạng thái; ứng viên nhận thông báo.

**Điều kiện trước:** Đã đăng nhập; có tin của mình và hồ sơ ứng tuyển vào tin đó.
**Điều kiện sau:** Trạng thái hồ sơ được cập nhật; ứng viên nhận thông báo.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Nhà tuyển dụng | Mở danh sách hồ sơ ứng tuyển | Trả hồ sơ xếp giảm dần theo điểm phù hợp |
| 2 | Nhà tuyển dụng | Mở hồ sơ và CV ứng viên | Chỉ trả dữ liệu nếu ứng viên đã ứng tuyển hoặc bật hiển thị; đánh dấu Đã xem |
| 3 | Nhà tuyển dụng | Chọn trạng thái mới (Mời phỏng vấn/Từ chối/Đã nhận), nhập ghi chú | Kiểm tra bước chuyển trạng thái hợp lệ, lưu trạng thái mới |
| 4 | Hệ thống | | Gửi thông báo qua email và trong hệ thống cho ứng viên |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Chuyển trạng thái không hợp lệ (ví dụ Đã rút → Đã nhận) | Từ chối | Không thể chuyển sang trạng thái này. |
| E2 | Xem hồ sơ của ứng viên đang ẩn | Không trả dữ liệu | Ứng viên không chia sẻ hồ sơ. |
| E3 | Thao tác trên tin của người khác | Từ chối | Bạn không phải chủ tin này. |

### Quy tắc nghiệp vụ
- BR-05: Nhà tuyển dụng chỉ xem CV của ứng viên đã ứng tuyển vào tin của mình hoặc đang bật hiển thị.
- Trạng thái hợp lệ: Đã nộp → Đã xem → Mời phỏng vấn → Đã nhận/Từ chối; Đã rút là trạng thái kết thúc.

---

## QT-11 — Xem ứng viên gợi ý cho tin

**Tóm tắt:** Nhà tuyển dụng xem danh sách ứng viên có hồ sơ phù hợp với một tin của mình.

**Điều kiện trước:** Đã đăng nhập; có tin Đã duyệt của mình.
**Điều kiện sau:** Danh sách ứng viên gợi ý được hiển thị.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Nhà tuyển dụng | Chọn tin, yêu cầu xem ứng viên gợi ý | Đề xuất ứng viên phù hợp, chỉ gồm ứng viên đang bật hiển thị |
| 2 | Hệ thống | | Hiển thị danh sách kèm điểm phù hợp, kỹ năng khớp/thiếu |
| 3 | Nhà tuyển dụng | Mở hồ sơ và CV một ứng viên | Kiểm tra BR-05 trước khi trả dữ liệu |

### Quy tắc nghiệp vụ
- BR-05: Chỉ gồm ứng viên đang bật hiển thị hồ sơ hoặc đã ứng tuyển.

---

## QT-12 — Ghi nhận phản hồi và lưu tin

**Tóm tắt:** Hệ thống ghi nhận hành vi xem/lưu/bỏ lưu/ứng tuyển/bỏ qua của ứng viên để hiệu chỉnh gợi ý và cho phép xem lại việc làm đã lưu.

**Điều kiện trước:** Đã đăng nhập vai trò Ứng viên.
**Điều kiện sau:** Sự kiện phản hồi được ghi nhận; danh sách việc làm đã lưu được cập nhật.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Ứng viên | Xem/lưu/bỏ lưu/ứng tuyển/bỏ qua một tin | Ghi nhận sự kiện tương ứng |
| 2 | Hệ thống | | Cập nhật trạng thái đã lưu theo sự kiện gần nhất (Lưu/Bỏ lưu) |
| 3 | Ứng viên | Mở khối Việc làm đã lưu | Hiển thị các tin đang lưu, cho bỏ lưu |

### Quy tắc nghiệp vụ
- FR-25: Tín hiệu phản hồi dùng để hiệu chỉnh trọng số và đánh giá mô hình.

---

## QT-13 — Nhận thông báo

**Tóm tắt:** Người dùng nhận thông báo qua email và trong hệ thống khi có sự kiện liên quan (đổi trạng thái ứng tuyển, ứng viên rút hồ sơ).

**Điều kiện trước:** Có sự kiện phát sinh thông báo.
**Điều kiện sau:** Thông báo được gửi và hiển thị; người dùng đánh dấu đã đọc.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Hệ thống | | Tạo thông báo cho người nhận theo sự kiện |
| 2 | Hệ thống | | Gửi email và tạo thông báo trong hệ thống |
| 3 | Người dùng | Mở danh sách thông báo, bấm một thông báo | Đánh dấu đã đọc, mở đối tượng liên quan |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Gửi email thất bại | Ghi nhận trạng thái gửi thất bại, không làm hỏng nghiệp vụ | (thông báo trong hệ thống vẫn hiển thị) |

### Quy tắc nghiệp vụ
- FR-26: Thông báo qua email và trong hệ thống khi trạng thái ứng tuyển đổi.

---

## QT-14 — Quản lý người dùng, danh mục và thống kê

**Tóm tắt:** Quản trị viên xem/khóa/mở khóa tài khoản, quản lý danh mục ngành nghề/kỹ năng và xem thống kê cơ bản.

**Điều kiện trước:** Đã đăng nhập vai trò Quản trị viên.
**Điều kiện sau:** Tài khoản/danh mục được cập nhật; số liệu thống kê được hiển thị.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Quản trị viên | Xem danh sách tài khoản, lọc theo vai trò/trạng thái | Hiển thị danh sách |
| 2 | Quản trị viên | Khóa/mở khóa tài khoản | Đổi trạng thái Hoạt động/Bị khoá; tài khoản khoá không đăng nhập, không ứng tuyển |
| 3 | Quản trị viên | Thêm/sửa/ẩn danh mục ngành nghề, kỹ năng | Lưu danh mục |
| 4 | Quản trị viên | Xem thống kê | Hiển thị tin đã duyệt, số ứng viên, hồ sơ chờ xử lý, tin chờ duyệt |

### Luồng lỗi / ngoại lệ
| Mã | Tình huống | Hệ thống xử lý | Thông báo cho người dùng |
|---|---|---|---|
| E1 | Tự khóa tài khoản của chính mình | Từ chối | Không thể khóa tài khoản của chính bạn. |

### Quy tắc nghiệp vụ
- BR-10: Quản trị viên khóa được tài khoản vi phạm; tài khoản bị khóa không đăng nhập/ứng tuyển được.

---

## QT-15 — Tự động đóng tin hết hạn

**Tóm tắt:** Hệ thống tự động đóng các tin đã duyệt khi quá hạn nộp.

**Điều kiện trước:** Có tin Đã duyệt có hạn nộp đã qua.
**Điều kiện sau:** Tin chuyển sang Đã đóng, không nhận hồ sơ và không còn trong gợi ý.

### Luồng chính
| Bước | Ai | Hành động | Hệ thống xử lý |
|---|---|---|---|
| 1 | Hệ thống (định kỳ) | Kiểm tra tin Đã duyệt có hạn nộp < hôm nay | Chuyển các tin đó sang Đã đóng |
| 2 | Hệ thống | | Loại tin khỏi tập gợi ý, dừng nhận hồ sơ |

### Quy tắc nghiệp vụ
- BR-07: Tin tự đóng khi hết hạn nộp; thời hạn mặc định 30 ngày kể từ ngày duyệt.
