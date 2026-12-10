package vn.tuyendung.backend.job.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Tin tuyển dụng trả về cho nhà tuyển dụng (M22). Enum trả dạng mã (INTERN, FULLTIME...)
 * để frontend tự hiển thị nhãn tiếng Việt.
 */
public record TinTuyenDungResponse(
        Long jobId,
        Long companyId,
        String title,
        String description,
        String requiredSkills,
        BigDecimal minExperience,
        String jobLevel,
        String location,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String workType,
        LocalDate deadline,
        String status,
        String rejectReason,
        Long industryId,
        List<TinKyNangResponse> skills,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
