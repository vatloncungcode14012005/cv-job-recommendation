package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import vn.tuyendung.backend.auth.entity.TrangThaiUngTuyen;

/**
 * M20/QT-07 — một dòng trong màn hình Hồ sơ đã nộp. {@code canWithdraw} để giao diện ẩn nút
 * Rút khi hồ sơ đã kết thúc (Đã nhận, Từ chối, Đã rút).
 */
public record UngTuyenListItemResponse(
        Long applicationId,
        Long jobId,
        String jobTitle,
        String company,
        String location,
        TrangThaiUngTuyen status,
        OffsetDateTime appliedAt,
        BigDecimal matchScore,
        boolean canWithdraw
) {
}
