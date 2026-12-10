package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * M32/FR-23 — dữ liệu gửi ai-service {@code POST /internal/v1/recommendations/job}: một tin và
 * Top-30 hồ sơ ứng viên gần vector tin nhất do backend lọc bằng pgvector; {@code simSemantic}
 * của mỗi hồ sơ là cosine similarity giữa vector tin và vector hồ sơ.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiJobRecommendationRequest(
        Job job,
        List<Profile> profiles,
        BigDecimal alpha,
        BigDecimal beta,
        BigDecimal gamma,
        LocalDate asOf
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Job(
            Long jobId,
            String location,
            BigDecimal salaryMax,
            BigDecimal minExperience,
            String jobLevel,
            String workType,
            List<AiRecommendationRequest.JobSkill> skills
    ) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Profile(
            Long profileId,
            Double simSemantic,
            String location,
            Long desiredSalaryMin,
            String workType,
            List<AiRecommendationRequest.Skill> skills,
            List<AiRecommendationRequest.Experience> experiences
    ) {
    }
}
