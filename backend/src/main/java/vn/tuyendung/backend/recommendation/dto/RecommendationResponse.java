package vn.tuyendung.backend.recommendation.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Phản hồi {@code GET /api/v1/candidates/me/recommendations} (M16/FR-21, FR-22, UC-10).
 * {@code fallback} là {@code null} khi có gợi ý đạt ngưỡng, {@code PROFILE_NOT_CONFIRMED}
 * (E1) hoặc {@code NO_MATCH} (E2).
 */
public record RecommendationResponse(
        OffsetDateTime generatedAt,
        String fallback,
        List<RecommendationItemResponse> items,
        FallbackItems fallbackItems,
        List<String> suggestedSkills,
        BehaviorInsight behaviorInsight
) {

    public static final String PROFILE_NOT_CONFIRMED = "PROFILE_NOT_CONFIRMED";
    public static final String NO_MATCH = "NO_MATCH";

    public RecommendationResponse(
            OffsetDateTime generatedAt,
            String fallback,
            List<RecommendationItemResponse> items,
            FallbackItems fallbackItems,
            List<String> suggestedSkills) {
        this(generatedAt, fallback, items, fallbackItems, suggestedSkills, null);
    }

    public record FallbackItems(
            List<RecommendationFallbackJobResponse> latestJobs,
            List<RecommendationFallbackJobResponse> mostViewedJobs
    ) {
    }

    public record BehaviorInsight(
            int windowDays,
            long savedCount,
            long appliedCount,
            long skippedCount,
            long viewedCount,
            int adjustedItemsCount
    ) {
    }
}
