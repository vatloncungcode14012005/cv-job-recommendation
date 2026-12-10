package vn.tuyendung.backend.employer.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * M32/FR-23 — một ứng viên được gợi ý cho tin của nhà tuyển dụng, kèm điểm phù hợp và
 * kỹ năng khớp/thiếu để hiển thị ở màn hình M-N3.
 */
public record RecommendedCandidateItemResponse(
        Long profileId,
        String fullName,
        String desiredPosition,
        String location,
        BigDecimal matchScore,
        List<String> matchedSkills,
        List<String> missingSkills
) {
}
