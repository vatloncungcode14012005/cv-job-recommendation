package vn.tuyendung.backend.auth.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

public record RegisterRequest(
        @NotBlank(message = "Email không được để trống")
        @Email(message = "Email không hợp lệ")
        @Size(max = 255, message = "Email tối đa 255 ký tự")
        String email,

        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự")
        String password,

        @NotBlank(message = "Vui lòng nhập lại mật khẩu")
        String confirmPassword,

        @NotNull(message = "Vai trò không được để trống")
        VaiTroTaiKhoan role,

        @NotNull(message = "Vui lòng đồng ý xử lý dữ liệu cá nhân")
        @AssertTrue(message = "Vui lòng đồng ý xử lý dữ liệu cá nhân")
        Boolean consent
) {
}
