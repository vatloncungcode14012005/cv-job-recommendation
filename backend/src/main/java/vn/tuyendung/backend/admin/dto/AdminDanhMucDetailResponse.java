package vn.tuyendung.backend.admin.dto;

import java.time.OffsetDateTime;
import java.util.List;

import vn.tuyendung.backend.common.entity.LoaiDanhMuc;

/**
 * M39 — chi tiết một danh mục (ngành nghề/kỹ năng).
 */
public record AdminDanhMucDetailResponse(
        Long categoryId,
        LoaiDanhMuc type,
        String name,
        Long parentId,
        boolean isActive,
        List<String> aliases,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
