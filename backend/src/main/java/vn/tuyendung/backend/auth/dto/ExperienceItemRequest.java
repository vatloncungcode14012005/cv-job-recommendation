package vn.tuyendung.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ExperienceItemRequest(
        @NotBlank(message = "Chức danh không được để trống.")
        @Size(max = 150, message = "Chức danh tối đa 150 ký tự.")
        String chucDanh,

        @NotBlank(message = "Tên công ty không được để trống.")
        @Size(max = 150, message = "Tên công ty tối đa 150 ký tự.")
        String congTy,

        @NotNull(message = "Ngày bắt đầu không được để trống.")
        LocalDate ngayBatDau,

        LocalDate ngayKetThuc,

        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự.")
        String moTa
) {
}
