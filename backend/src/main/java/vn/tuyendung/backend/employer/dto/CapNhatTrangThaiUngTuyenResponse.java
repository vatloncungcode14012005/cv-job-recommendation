package vn.tuyendung.backend.employer.dto;

import java.time.OffsetDateTime;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * M30/QT-10 bước 3 — kết quả cập nhật trạng thái: trạng thái mới, ghi chú đang lưu
 * (giữ ghi chú cũ nếu lần này không nhập) và thời điểm cập nhật.
 */
public record CapNhatTrangThaiUngTuyenResponse(
        Long applicationId,
        TrangThaiUngTuyen status,
        String note,
        OffsetDateTime updatedAt
) {
}
