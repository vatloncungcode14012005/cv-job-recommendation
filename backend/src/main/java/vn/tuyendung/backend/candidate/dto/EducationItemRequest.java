package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record EducationItemRequest(
        @NotBlank(message = "Tên trường không được để trống.")
        @Size(max = 200, message = "Tên trường tối đa 200 ký tự.")
        String school,

        @Size(max = 150, message = "Ngành học tối đa 150 ký tự.")
        String major,

        @Size(max = 100, message = "Bằng cấp tối đa 100 ký tự.")
        String degree,

        LocalDate startDate,

        LocalDate endDate
) {
}
