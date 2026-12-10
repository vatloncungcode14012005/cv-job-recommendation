package vn.tuyendung.backend.admin.dto;

import java.util.List;

/**
 * M25 — kết quả phân trang danh sách tin chờ duyệt của quản trị viên.
 */
public record AdminTinPendingPageResponse(
        List<AdminTinPendingListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
