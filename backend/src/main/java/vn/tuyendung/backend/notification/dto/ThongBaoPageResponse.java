package vn.tuyendung.backend.notification.dto;

import java.util.List;

/**
 * M36/M-06 — một trang thông báo trong hệ thống, mới nhất trước. `unreadCount` phục vụ số trên
 * biểu tượng chuông của thanh điều hướng (FR-26).
 */
public record ThongBaoPageResponse(
        List<ThongBaoItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        long unreadCount
) {
}
