package vn.tuyendung.backend.candidate.dto;

import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.candidate.entity.TrangThaiTrichXuat;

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
