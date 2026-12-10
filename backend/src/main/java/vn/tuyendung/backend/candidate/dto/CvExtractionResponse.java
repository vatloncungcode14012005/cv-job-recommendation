package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Kết quả polling trạng thái trích xuất CV (M10, FR-07, UC-07).
 * {@code extractedText} và dữ liệu cấu trúc chỉ trả khi DONE; lỗi trả {@code errorCode}/{@code errorMessage}.
 */
public record CvExtractionResponse(
        Long cvId,
        TrangThaiTrichXuat extractionStatus,
        String extractedText,
        String errorCode,
        String errorMessage,
        String desiredPosition,
        List<SkillResponse> skills,
        List<ExperienceResponse> experiences,
        List<EducationResponse> educations,
        OffsetDateTime updatedAt
) {
}
