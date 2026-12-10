package vn.tuyendung.backend.admin.dto;

/**
 * M26 — lý do từ chối tin do quản trị viên nhập. Bắt buộc theo QT-09 E2 và BR-06;
 * service kiểm tra rỗng/khoảng trắng để trả {@code 400 TIN_REJECT_REASON_REQUIRED}.
 */
public record AdminTinRejectRequest(String reason) {
}
