package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.util.List;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * Dữ liệu gửi ai-service {@code POST /internal/v1/job-analysis/extract} (M27/FR-15).
 * Dùng snake_case trên dây để khớp mô hình Pydantic phía Python.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiJobAnalysisRequest(
        Long jobId,
        String title,
        String description,
        String requiredSkills,
        List<String> skills,
        BigDecimal minExperience,
        String jobLevel,
        String location,
        String workType,
        String industry,
        List<Skill> skillCatalog
) {

    /** Tên chuẩn + aliases để ai-service nhận diện kỹ năng trong văn bản tin. */
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Skill(String name, List<String> aliases) {
    }
}
