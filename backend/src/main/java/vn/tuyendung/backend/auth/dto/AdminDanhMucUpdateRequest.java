package vn.tuyendung.backend.auth.dto;

import java.util.List;

import vn.tuyendung.backend.auth.entity.LoaiDanhMuc;

/**
 * M39 — yêu cầu cập nhật danh mục bởi quản trị viên.
 * Các trường nullable không truyền thì giữ nguyên giá trị cũ.
 */
public record AdminDanhMucUpdateRequest(
        String name,
        LoaiDanhMuc type,
        Boolean isActive,
        Long parentId,
        List<String> aliases
) {
}
