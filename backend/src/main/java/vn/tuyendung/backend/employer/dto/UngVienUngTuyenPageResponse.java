package vn.tuyendung.backend.employer.dto;

import java.util.List;

/**
 * M28/QT-10 — trang danh sách hồ sơ ứng tuyển của một tin, sắp giảm dần theo điểm snapshot
 * ({@code match_score}), hồ sơ chưa có điểm xếp cuối.
 */
public record UngVienUngTuyenPageResponse(
        List<UngVienUngTuyenListItemResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
