package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

public record TokenResponse(
        Long accountId,
        String email,
        VaiTroTaiKhoan role,
        TrangThaiTaiKhoan status,
        String tokenType,
        String accessToken,
        long accessTokenExpiresInSeconds,
        String refreshToken,
        long refreshTokenExpiresInSeconds
) {
}
