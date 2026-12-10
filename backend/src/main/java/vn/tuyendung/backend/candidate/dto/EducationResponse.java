package vn.tuyendung.backend.candidate.dto;

import java.time.LocalDate;

public record EducationResponse(
        Long eduId,
        String school,
        String major,
        String degree,
        LocalDate startDate,
        LocalDate endDate
) {
}
