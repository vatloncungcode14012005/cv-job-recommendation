package vn.tuyendung.backend.recommendation.dto;

import java.time.OffsetDateTime;

/**
 * Phản hồi {@code POST /api/v1/candidates/me/recommendations/refresh} (202 Accepted).
 */
public record RecommendationRefreshResponse(
        Long profileId,
        String status,
        OffsetDateTime requestedAt
) {
}

