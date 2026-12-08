package vn.tuyendung.backend.auth.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * M24 — một tin trong danh sách tin của nhà tuyển dụng, kèm trạng thái và số hồ sơ ứng tuyển.
 * {@code applicationCount} không tính hồ sơ ứng viên đã rút ({@code WITHDRAWN}).
 */
public record TinTuyenDungListItemResponse(
        Long jobId,
        String title,
        String status,
        String location,
        String workType,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        LocalDate deadline,
        long applicationCount,
        String rejectReason,
        OffsetDateTime submittedAt,
        OffsetDateTime approvedAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
