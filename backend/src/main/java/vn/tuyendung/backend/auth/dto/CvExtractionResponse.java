package vn.tuyendung.backend.auth.dto;

import vn.tuyendung.backend.auth.entity.TrangThaiTrichXuat;

import java.time.OffsetDateTime;

/**
 * Kết quả polling trạng thái trích xuất (M10). {@code extractedText} chỉ trả khi đã DONE.
 */
public record CvExtractionResponse(
        Long cvId,
        TrangThaiTrichXuat extractionStatus,
        String extractedText,
        OffsetDateTime updatedAt
) {
}
