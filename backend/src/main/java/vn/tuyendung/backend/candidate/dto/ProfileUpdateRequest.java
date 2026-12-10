package vn.tuyendung.backend.candidate.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import vn.tuyendung.backend.common.dto.ValidLuong;

@ValidLuong(message = "Mức lương tối thiểu không được lớn hơn mức lương tối đa.")
public record ProfileUpdateRequest(
        @NotBlank(message = "Vui lòng nhập họ tên.")
        String fullName,
        @Email(message = "Email không hợp lệ.")
        String email,
        String phone,
        String location,
        @PositiveOrZero(message = "Mức lương không được là số âm.")
        Long desiredSalaryMin,
        @PositiveOrZero(message = "Mức lương không được là số âm.")
        Long desiredSalaryMax,
        String desiredPosition,
        String workType,
        Boolean visibilityFlag
) {
}
