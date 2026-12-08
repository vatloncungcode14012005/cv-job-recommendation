package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;

public record VerifyEmailResponse(
        Long accountId,
        String email,
        TrangThaiTaiKhoan status,
        String message
) {
}
