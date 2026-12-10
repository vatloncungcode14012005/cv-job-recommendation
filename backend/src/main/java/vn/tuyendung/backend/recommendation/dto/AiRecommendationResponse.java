package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Kết quả ai-service cho chấm điểm lai hồ sơ–tin (M15): điểm tổng, các thành phần
 * và kỹ năng khớp/thiếu để M16 hiển thị Top-10.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiRecommendationResponse(
        BigDecimal alpha,
        BigDecimal beta,
        BigDecimal gamma,
        List<Item> items
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Item(
            Long jobId,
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
