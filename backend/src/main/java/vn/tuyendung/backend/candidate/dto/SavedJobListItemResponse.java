package vn.tuyendung.backend.candidate.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * M35/QT-12 — một việc làm ứng viên đang lưu, suy ra từ sự kiện {@code SAVE}/{@code UNSAVE}
 * gần nhất. {@code open} cho biết tin còn nhận hồ sơ (đã duyệt, chưa quá hạn) để giao diện
 * gắn nhãn "đã đóng"; {@code savedAt} là thời điểm bấm lưu.
 */
public record SavedJobListItemResponse(
        Long jobId,
        String title,
        String companyName,
        String companyLogoUrl,
        String location,
        String workType,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        LocalDate deadline,
        Long industryId,
        String industryName,
        OffsetDateTime savedAt,
        boolean open
) {
}
