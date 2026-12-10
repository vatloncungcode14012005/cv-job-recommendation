package vn.tuyendung.backend.admin.dto;

import java.util.List;

public record AdminCategoryPageResponse(
        List<AdminDanhMucListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}

