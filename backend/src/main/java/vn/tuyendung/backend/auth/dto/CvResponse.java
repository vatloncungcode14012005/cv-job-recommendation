package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;

import java.time.OffsetDateTime;

public record CvResponse(
        Long cvId,
        String fileName,
        LoaiTepCv fileType,
        Integer fileSizeKb,
        Boolean isPrimary,
        TrangThaiTrichXuat extractionStatus,
        OffsetDateTime uploadedAt
) {
}
