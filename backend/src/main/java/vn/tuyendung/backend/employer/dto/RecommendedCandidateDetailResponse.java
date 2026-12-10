package vn.tuyendung.backend.employer.dto;

import java.time.OffsetDateTime;
import java.util.List;

import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;

/**
 * M33/QT-11 bước 3 — chi tiết hồ sơ một ứng viên gợi ý cho tin của nhà tuyển dụng: thông tin
 * liên hệ, CV chính (nếu có) và kỹ năng/kinh nghiệm/học vấn. Chỉ trả khi ứng viên đang bật hiển
 * thị và hồ sơ đã xác nhận (BR-05).
 */
public record RecommendedCandidateDetailResponse(
        Long jobId,
        Long profileId,
        String fullName,
        String email,
        String phone,
        String location,
        String desiredPosition,
        Long desiredSalaryMin,
        Long desiredSalaryMax,
        HinhThucLamViec workType,
        CvInfo cv,
        List<SkillResponse> skills,
        List<ExperienceResponse> experiences,
        List<EducationResponse> educations
) {

    /** CV chính (hoặc CV còn lại mới nhất) ứng viên dùng cho hồ sơ; {@code null} nếu không có. */
    public record CvInfo(
            Long cvId,
            String fileName,
            String fileType,
            Integer fileSizeKb,
            OffsetDateTime uploadedAt,
            String extractionStatus,
            boolean fileAvailable
    ) {
    }
}
