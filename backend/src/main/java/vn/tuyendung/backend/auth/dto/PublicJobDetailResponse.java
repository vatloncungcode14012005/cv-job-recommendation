package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * M13/QT-05 bước 3 — chi tiết một tin công khai (tin đã duyệt, còn hạn nộp), kèm hồ sơ công ty,
 * ngành nghề và kỹ năng yêu cầu. {@code match} chỉ có khi người xem đã đăng nhập, đã xác nhận hồ sơ
 * và từng được chấm điểm cho tin này — lấy từ cache {@code ket_qua_goi_y} (M17), không gọi lại AI.
 */
public record PublicJobDetailResponse(
        Long jobId,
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
        Long industryId,
        String industryName,
        CompanyInfo company,
        List<TinKyNangResponse> skills,
        OffsetDateTime approvedAt,
        OffsetDateTime createdAt,
        MatchInfo match,
        List<PublicJobListItemResponse> similarJobs
) {

    /** Hồ sơ công ty đăng tin, lấy từ {@code ho_so_cong_ty}. */
    public record CompanyInfo(
            Long companyId,
            String name,
            String website,
            String address,
            String description,
            String logoUrl,
            String companySize
    ) {
    }

    /** Điểm phù hợp gần nhất của ứng viên với tin, kèm kỹ năng khớp/thiếu. */
    public record MatchInfo(
            BigDecimal score,
            List<String> matchedSkills,
            List<String> missingSkills
    ) {
    }
}
