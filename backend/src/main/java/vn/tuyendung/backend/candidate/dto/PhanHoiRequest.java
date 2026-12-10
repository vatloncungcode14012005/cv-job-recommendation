package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotNull;

import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;

/**
 * M34/QT-12 — ứng viên ghi nhận một hành động phản hồi (xem/lưu/bỏ lưu/ứng tuyển/bỏ qua)
 * trên một tin tuyển dụng.
 */
public record PhanHoiRequest(
        @NotNull(message = "Vui lòng chọn tin tuyển dụng.")
        Long jobId,

        @NotNull(message = "Vui lòng chọn hành động phản hồi.")
        HanhDongPhanHoi action
) {
}
