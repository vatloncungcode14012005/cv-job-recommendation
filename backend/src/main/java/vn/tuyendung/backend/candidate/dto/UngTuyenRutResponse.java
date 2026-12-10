package vn.tuyendung.backend.candidate.dto;

import java.time.OffsetDateTime;

import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;

/**
 * M20/QT-07 — kết quả rút hồ sơ: trạng thái mới luôn là {@code WITHDRAWN}.
 */
public record UngTuyenRutResponse(
        Long applicationId,
        TrangThaiUngTuyen status,
        OffsetDateTime updatedAt
) {
}
