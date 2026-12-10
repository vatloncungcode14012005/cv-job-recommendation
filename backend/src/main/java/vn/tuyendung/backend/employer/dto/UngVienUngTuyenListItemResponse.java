package vn.tuyendung.backend.employer.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * M28/QT-10 — một dòng trong danh sách hồ sơ ứng tuyển của nhà tuyển dụng.
 * {@code matchScore} là điểm phù hợp đã chốt tại thời điểm ứng viên nộp (snapshot trong
 * {@code ho_so_ung_tuyen}), không phải điểm được tính lại — nhờ vậy thứ tự danh sách ổn định
 * kể cả khi gợi ý của ứng viên thay đổi về sau.
 */
public record UngVienUngTuyenListItemResponse(
        Long applicationId,
        Long profileId,
        String fullName,
        String desiredPosition,
        TrangThaiUngTuyen status,
        OffsetDateTime appliedAt,
        BigDecimal matchScore
) {
}
