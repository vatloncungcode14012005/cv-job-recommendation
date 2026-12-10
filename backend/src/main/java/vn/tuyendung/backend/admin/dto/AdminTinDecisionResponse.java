package vn.tuyendung.backend.admin.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * M26/M27 — kết quả duyệt hoặc từ chối một tin của quản trị viên (QT-09 bước 2 và 4).
 * Khi duyệt, {@code deadline} là hạn nộp mặc định (ngày duyệt + 30) nếu tin chưa có hạn
 * và {@code analysis} báo tin đã được đưa vào hàng đợi phân tích (FR-15).
 */
public record AdminTinDecisionResponse(
        Long jobId,
        String status,
        LocalDate deadline,
        OffsetDateTime approvedAt,
        String rejectReason,
        OffsetDateTime updatedAt,
        Analysis analysis
) {

    /** Trạng thái phân tích tin bất đồng bộ sau khi duyệt (M27). */
    public record Analysis(Long jobId, String status) {
    }
}
