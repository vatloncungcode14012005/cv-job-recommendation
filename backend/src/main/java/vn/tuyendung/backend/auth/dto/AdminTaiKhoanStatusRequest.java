package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;

/**
 * M38 — yêu cầu đổi trạng thái tài khoản do quản trị viên thực hiện.
 * Chỉ dùng để PATCH /api/v1/admin/accounts/{id}/status.
 */
public record AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan newStatus) {
}
