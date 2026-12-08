package vn.tuyendung.backend.auth.dto;

import java.util.List;

/**
 * M24 — kết quả phân trang danh sách tin của nhà tuyển dụng.
 */
public record TinTuyenDungPageResponse(
        List<TinTuyenDungListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
