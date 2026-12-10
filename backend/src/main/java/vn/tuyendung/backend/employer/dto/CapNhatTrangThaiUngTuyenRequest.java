package vn.tuyendung.backend.employer.dto;

import jakarta.validation.constraints.NotNull;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * M30/QT-10 bước 3 — nhà tuyển dụng chọn trạng thái mới cho hồ sơ ứng tuyển và nhập ghi chú.
 * Trạng thái phải nằm trong ma trận Bảng 5.20 (service kiểm tra); ghi chú tuỳ chọn, chỉ ghi
 * đè khi có nội dung mới.
 */
public record CapNhatTrangThaiUngTuyenRequest(
        @NotNull(message = "Vui lòng chọn trạng thái mới.")
        TrangThaiUngTuyen status,
        String note
) {
}
