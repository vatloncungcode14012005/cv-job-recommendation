package vn.tuyendung.backend.admin.dto;

import java.util.List;

import vn.tuyendung.backend.common.entity.LoaiDanhMuc;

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
