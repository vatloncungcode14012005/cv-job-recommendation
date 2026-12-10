package vn.tuyendung.backend.recommendation.dto;

import java.time.OffsetDateTime;

/**
 * Phản hồi {@code GET /api/v1/candidates/me/recommendations/status} (FR-24).
 */
public record RecommendationStatusResponse(
        String profileStatus,
        boolean hasVector,
        String status,
        OffsetDateTime lastGeneratedAt,
        OffsetDateTime expiresAt,
        long cachedCount
) {
}

