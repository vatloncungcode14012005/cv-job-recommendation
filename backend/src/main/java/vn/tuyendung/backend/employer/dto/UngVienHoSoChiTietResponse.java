package vn.tuyendung.backend.employer.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.candidate.dto.EducationResponse;
import vn.tuyendung.backend.candidate.dto.ExperienceResponse;
import vn.tuyendung.backend.candidate.dto.SkillResponse;

/**
 * M29/QT-10 bước 2 — chi tiết một hồ sơ ứng tuyển cho nhà tuyển dụng: thông tin liên hệ của
 * ứng viên, CV đã nộp, kỹ năng/kinh nghiệm/học vấn của hồ sơ, thư giới thiệu và snapshot điểm
 * phù hợp. Mở chi tiết hồ sơ đang `SUBMITTED` chuyển luôn sang `VIEWED` (Đã xem).
 */
public record UngVienHoSoChiTietResponse(
        Long applicationId,
        Long jobId,
        TrangThaiUngTuyen status,
        OffsetDateTime appliedAt,
        BigDecimal matchScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        String coverLetter,
        String note,
        CandidateInfo candidate,
        CvInfo cv,
        List<SkillResponse> skills,
        List<ExperienceResponse> experiences,
        List<EducationResponse> educations
) {

    /** Thông tin ứng viên nhà tuyển dụng được xem khi hồ sơ đã ứng tuyển vào tin của mình (BR-05). */
    public record CandidateInfo(
            Long profileId,
            String fullName,
            String email,
            String phone,
            String location,
            String desiredPosition,
            Long desiredSalaryMin,
            Long desiredSalaryMax,
            String workType
    ) {
    }

    /** CV đã dùng để ứng tuyển; {@code null} nếu hồ sơ ứng tuyển không còn tham chiếu CV. */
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
