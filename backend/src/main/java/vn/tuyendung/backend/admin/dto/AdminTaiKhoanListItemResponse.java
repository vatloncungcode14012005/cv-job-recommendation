package vn.tuyendung.backend.admin.dto;

import java.time.OffsetDateTime;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;

/**
 * M38 — một dòng trong danh sách tài khoản do quản trị viên xem.
 */
public record AdminTaiKhoanListItemResponse(
        Long accountId,
        String email,
        VaiTroTaiKhoan role,
        TrangThaiTaiKhoan status,
        OffsetDateTime lastLoginAt,
        OffsetDateTime createdAt
) {
}
