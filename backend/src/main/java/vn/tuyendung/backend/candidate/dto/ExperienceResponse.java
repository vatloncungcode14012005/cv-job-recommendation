package vn.tuyendung.backend.candidate.dto;

import java.time.LocalDate;

public record ExperienceResponse(
        Long expId,
        String title,
        String company,
        LocalDate startDate,
        LocalDate endDate,
        String description
) {
}
