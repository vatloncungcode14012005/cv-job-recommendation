package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * M12/QT-05 — một tin trong danh sách tin công khai. Chỉ chứa tin đã duyệt và còn hạn nộp,
 * kèm tên/logo công ty và tên kỹ năng để hiển thị thẻ tin trên trang tìm việc.
 */
public record PublicJobListItemResponse(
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
        List<String> skills,
        OffsetDateTime approvedAt
) {
}
