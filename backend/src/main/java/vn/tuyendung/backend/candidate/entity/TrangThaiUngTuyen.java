package vn.tuyendung.backend.candidate.entity;

/**
 * Trạng thái hồ sơ ứng tuyển (enum {@code trang_thai_ung_tuyen} trong V1).
 * Trigger {@code trg_ho_so_ung_tuyen_trang_thai} chặn chuyển trạng thái sai (Bảng 5.20).
 */
public enum TrangThaiUngTuyen {
    SUBMITTED,
    VIEWED,
    INTERVIEW,
    REJECTED,
    HIRED,
    WITHDRAWN
}
