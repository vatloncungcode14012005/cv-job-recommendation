package vn.tuyendung.backend.admin.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;

/**
 * M38 — yêu cầu đổi trạng thái tài khoản (ACTIVE / LOCKED) bởi quản trị viên.
 */
public record AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan status) {
}
