package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ExperienceItemRequest(
        @NotBlank(message = "Chức danh không được để trống.")
        @Size(max = 150, message = "Chức danh tối đa 150 ký tự.")
        String title,

        @NotBlank(message = "Tên công ty không được để trống.")
        @Size(max = 150, message = "Tên công ty tối đa 150 ký tự.")
        String company,

        @NotNull(message = "Ngày bắt đầu không được để trống.")
        LocalDate startDate,

        LocalDate endDate,

        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự.")
        String description
) {
}
