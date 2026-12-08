package vn.tuyendung.backend.auth.dto;

import java.time.OffsetDateTime;

import vn.tuyendung.backend.auth.entity.HanhDongPhanHoi;

/**
 * M34/QT-12 — kết quả ghi nhận một sự kiện phản hồi: mã sự kiện vừa tạo, tin, hành động
 * và thời điểm ghi nhận.
 */
public record PhanHoiResponse(
        Long feedbackId,
        Long jobId,
        HanhDongPhanHoi action,
        OffsetDateTime recordedAt
) {
}
