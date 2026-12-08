package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

public record RegisterResponse(
        Long accountId,
        String email,
        VaiTroTaiKhoan role,
        TrangThaiTaiKhoan status,
        String message
) {
}
