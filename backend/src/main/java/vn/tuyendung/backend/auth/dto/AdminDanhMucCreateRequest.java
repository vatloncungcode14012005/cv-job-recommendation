package vn.tuyendung.backend.auth.dto;

import java.util.List;

import vn.tuyendung.backend.auth.entity.LoaiDanhMuc;

/**
 * M39 — yêu cầu tạo danh mục (ngành nghề hoặc kỹ năng) bởi quản trị viên.
 */
public record AdminDanhMucCreateRequest(
        String name,
        LoaiDanhMuc type,
        Boolean isActive,
        Long parentId,
        List<String> aliases
) {
}
