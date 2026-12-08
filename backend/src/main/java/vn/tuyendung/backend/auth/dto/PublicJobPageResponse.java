package vn.tuyendung.backend.auth.dto;

import java.util.List;

/**
 * M12/QT-05 — kết quả phân trang danh sách tin công khai.
 */
public record PublicJobPageResponse(
        List<PublicJobListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
