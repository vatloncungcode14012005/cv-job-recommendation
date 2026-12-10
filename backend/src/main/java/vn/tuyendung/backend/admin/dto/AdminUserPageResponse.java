package vn.tuyendung.backend.admin.dto;

import java.util.List;

public record AdminUserPageResponse(
        List<AdminTaiKhoanListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}

