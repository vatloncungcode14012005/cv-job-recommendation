package vn.tuyendung.backend.auth.dto;

import java.time.OffsetDateTime;
import java.util.List;

import vn.tuyendung.backend.auth.entity.LoaiDanhMuc;

/**
 * M39 — một dòng trong danh sách danh mục (ngành nghề/kỹ năng).
 */
public record AdminDanhMucListItemResponse(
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
