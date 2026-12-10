package vn.tuyendung.backend.admin.dto;

import java.time.LocalDate;

/**
 * M26/M27 — quản trị viên có thể chọn hạn nộp khi duyệt tin.
 * Bỏ trống thì dùng hạn hiện có nếu còn hiệu lực, ngược lại mặc định ngày duyệt + 30 (BR-07).
 */
public record AdminTinApproveRequest(LocalDate deadline) {
}
