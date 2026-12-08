package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

public record CurrentUserResponse(
        Long accountId,
        String email,
        VaiTroTaiKhoan role,
        TrangThaiTaiKhoan status
) {
}
