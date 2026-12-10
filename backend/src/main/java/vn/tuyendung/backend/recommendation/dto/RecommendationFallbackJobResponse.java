package vn.tuyendung.backend.recommendation.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tin dự phòng khi hồ sơ chưa xác nhận hoặc không tin nào đạt ngưỡng 50% (M16, QT-06 E1/E2).
 */
public record RecommendationFallbackJobResponse(
        Long jobId,
        String title,
        String company,
        String location,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        LocalDate deadline
) {
}
