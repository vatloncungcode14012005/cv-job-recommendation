package vn.tuyendung.backend.admin.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * M25 — một tin trong danh sách tin chờ duyệt của quản trị viên (QT-09 bước 1).
 * Chỉ tóm tắt để lướt nhanh; nội dung đầy đủ lấy từ {@link AdminTinDetailResponse}.
 */
public record AdminTinPendingListItemResponse(
        Long jobId,
        String title,
        Long companyId,
        String companyName,
        Long industryId,
        String industryName,
        String location,
        String jobLevel,
        String workType,
        LocalDate deadline,
        OffsetDateTime submittedAt
) {
}
