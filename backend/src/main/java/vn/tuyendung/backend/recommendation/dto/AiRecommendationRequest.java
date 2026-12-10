package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Dữ liệu gửi ai-service {@code POST /internal/v1/recommendations/candidate} (M15/FR-21, FR-22).
 * Backend lọc cứng + lấy Top-30 bằng pgvector (M14) rồi gửi hồ sơ kèm {@code sim_semantic}
 * để Recommendation Engine chấm điểm lai.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiRecommendationRequest(
        Profile profile,
        List<Job> jobs,
        BigDecimal alpha,
        BigDecimal beta,
        BigDecimal gamma,
        LocalDate asOf
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Profile(
            Long profileId,
            String location,
            Long desiredSalaryMin,
            String workType,
            List<Skill> skills,
            List<Experience> experiences
    ) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Skill(Long categoryId, String name) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Experience(LocalDate startDate, LocalDate endDate) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Job(
            Long jobId,
            Double simSemantic,
            BigDecimal minExperience,
            String jobLevel,
            String location,
            BigDecimal salaryMax,
            String workType,
            List<JobSkill> skills
    ) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record JobSkill(Long categoryId, String name, Integer weight) {
    }
}
