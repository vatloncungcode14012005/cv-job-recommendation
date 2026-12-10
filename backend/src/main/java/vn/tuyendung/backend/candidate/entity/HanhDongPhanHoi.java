package vn.tuyendung.backend.candidate.entity;

/**
 * Hành động phản hồi của ứng viên (enum {@code hanh_dong_phan_hoi} trong V1).
 * {@code phan_hoi} là nhật ký chỉ thêm; trạng thái "đang lưu" của một tin được suy ra từ
 * sự kiện {@code SAVE}/{@code UNSAVE} gần nhất của cặp (hồ sơ, tin).
 */
public enum HanhDongPhanHoi {
    VIEW,
    SAVE,
    UNSAVE,
    APPLY,
    SKIP
}
