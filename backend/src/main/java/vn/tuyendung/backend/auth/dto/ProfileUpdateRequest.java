package vn.tuyendung.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

@ValidLuong(message = "Mức lương tối thiểu không được lớn hơn mức lương tối đa.")
public record ProfileUpdateRequest(
        @NotBlank(message = "Vui lòng nhập họ tên.")
        String hoTen,
        @Email(message = "Email không hợp lệ.")
        String email,
        String sdt,
        String diaChi,
        @PositiveOrZero(message = "Mức lương không được là số âm.")
        Long luongMin,
        @PositiveOrZero(message = "Mức lương không được là số âm.")
        Long luongMax,
        String viTriMongMuon,
        String diaDiemMongMuon,
        String hinhThucLam,
        String hinhThucLamMoTa,
        String noiQuanHe,
        Boolean visibilityFlag
) {
}
