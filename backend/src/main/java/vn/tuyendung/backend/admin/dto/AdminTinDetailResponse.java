package vn.tuyendung.backend.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import vn.tuyendung.backend.job.dto.TinKyNangResponse;

/**
 * M25 — toàn văn một tin tuyển dụng cho quản trị viên xem trước khi duyệt/từ chối (QT-09 bước 1).
 * Trả cả nội dung tin, hồ sơ công ty gửi tin, ngành nghề và danh sách kỹ năng kèm trọng số
 * để quản trị viên đối chiếu với quy định đăng tin.
 */
public record AdminTinDetailResponse(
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
        String status,
        String rejectReason,
        Long industryId,
        String industryName,
        CompanyInfo company,
        List<TinKyNangResponse> skills,
        OffsetDateTime submittedAt,
        OffsetDateTime approvedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    /** Thông tin công ty gửi tin, lấy từ {@code ho_so_cong_ty}. */
    public record CompanyInfo(
            Long companyId,
            String name,
            String website,
            String address,
            String logoUrl,
            String companySize
    ) {
    }
}
