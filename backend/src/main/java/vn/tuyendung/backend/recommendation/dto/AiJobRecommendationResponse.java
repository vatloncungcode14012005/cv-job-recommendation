package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * M32/FR-23 — kết quả ai-service cho gợi ý ứng viên của một tin: điểm tổng và kỹ năng
 * khớp/thiếu của từng hồ sơ, sắp giảm dần theo điểm.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiJobRecommendationResponse(
        BigDecimal alpha,
        BigDecimal beta,
        BigDecimal gamma,
        List<Item> items
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Item(
            Long profileId,
            BigDecimal score,
            BigDecimal simSemantic,
            BigDecimal simSkill,
            BigDecimal matchExperience,
            BigDecimal softFactor,
            List<String> matchedSkills,
            List<String> missingSkills
    ) {
    }
}
