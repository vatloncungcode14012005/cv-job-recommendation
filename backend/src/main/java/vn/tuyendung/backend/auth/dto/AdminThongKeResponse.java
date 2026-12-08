package vn.tuyendung.backend.auth.dto;

import java.time.OffsetDateTime;

/**
 * M40 — thống kê cơ bản cho quản trị viên (M-A2, QT-14 bước 4).
 * Chỉ số tổng thể không chứa dữ liệu cá nhân, trả từ {@code GET /api/v1/admin/statistics}.
 */
public record AdminThongKeResponse(
        long tongTin,
        long tinDraft,
        long tinChoDuyet,
        long tinDaDuyet,
        long tinTuChoi,
        long tinDaDong,
        long tongUngVien,
        long ungVienHoatDong,
        long ungVienChuaXacThuc,
        long ungVienBiKhoa,
        long tongHoSoUngTuyen,
        long hoSoDaNop,
        long hoSoDaXem,
        long hoSoMoiPhongThien,
        long hoSoDaNhan,
        long hoSoTuChoi,
        long hoSoDaRut,
        long tongCv
) {
}
