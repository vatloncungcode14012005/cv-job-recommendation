package vn.tuyendung.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyEmailRequest(
        @NotBlank(message = "Vui lòng cung cấp token xác thực.")
        String token
) {
}

