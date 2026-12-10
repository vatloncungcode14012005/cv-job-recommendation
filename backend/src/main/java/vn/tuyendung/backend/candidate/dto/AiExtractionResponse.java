package vn.tuyendung.backend.candidate.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.time.LocalDate;
import java.util.List;

/**
 * Phản hồi trích xuất CV có cấu trúc từ ai-service (FR-07, UC-07, M42–M43).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AiExtractionResponse(
        String text,
        Integer pageCount,
        String language,
        String desiredPosition,
        List<ExtractedSkill> skills,
        List<ExtractedExperience> experiences,
        List<ExtractedEducation> educations
) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ExtractedSkill(
            String name,
            Long categoryId
    ) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ExtractedExperience(
            String title,
            String company,
            LocalDate startDate,
            LocalDate endDate,
            String description
    ) {
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record ExtractedEducation(
            String school,
            String major,
            String degree,
            LocalDate startDate,
            LocalDate endDate
    ) {
    }
}
