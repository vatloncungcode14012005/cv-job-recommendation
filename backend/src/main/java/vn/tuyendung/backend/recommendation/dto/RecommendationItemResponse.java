package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Một tin trong Top-10 gợi ý (M16/FR-21, FR-22) kèm điểm và kỹ năng khớp/thiếu.
 */
public record RecommendationItemResponse(
        Long jobId,
        String title,
        String company,
        BigDecimal score,
        List<String> matchedSkills,
        List<String> missingSkills,
        LocalDate deadline,
        BigDecimal behaviorDelta,
        String behaviorReason
) {

    public RecommendationItemResponse(
            Long jobId,
            String title,
            String company,
            BigDecimal score,
            List<String> matchedSkills,
            List<String> missingSkills,
            LocalDate deadline) {
        this(jobId, title, company, score, matchedSkills, missingSkills, deadline, null, null);
    }
}
