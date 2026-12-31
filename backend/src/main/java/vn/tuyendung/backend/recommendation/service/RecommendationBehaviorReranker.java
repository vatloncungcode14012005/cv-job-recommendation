package vn.tuyendung.backend.recommendation.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;

/**
 * Re-ranking nhẹ theo hành vi (M34 → M16/M17, FR-24, Phần 1–4 §1.1.6):
 * - Hạ {@code -10} điểm đối với tin ứng viên đã {@code SKIP}.
 * - Cộng nhẹ {@code +2..+3} điểm cho tin tương đồng với các tin đã {@code SAVE}/{@code APPLY}
 *   (hoặc chính tin đã {@code SAVE}/{@code APPLY} nếu còn trong danh sách).
 * - Không loại tin đã {@code UNSAVE} khỏi danh sách gợi ý.
 *
 * Điểm luôn giữ trong 0–100 và thứ tự sau điều chỉnh giảm dần (hoà thì {@code job_id} tăng dần).
 * Re-ranking chạy trước khi lọc ngưỡng BR-09 (≥ 40%) và cắt Top-10 để không lọt tin dưới ngưỡng.
 */
@Service
public class RecommendationBehaviorReranker {

    static final BigDecimal DELTA_SKIP = BigDecimal.valueOf(-10);
    static final BigDecimal DELTA_SIMILAR_LOW = BigDecimal.valueOf(2);
    static final BigDecimal DELTA_SIMILAR_HIGH = BigDecimal.valueOf(3);
    static final double SIMILARITY_THRESHOLD_LOW = 0.65;
    static final double SIMILARITY_THRESHOLD_HIGH = 0.80;

    private static final BigDecimal MIN_SCORE = BigDecimal.ZERO;
    private static final BigDecimal MAX_SCORE = BigDecimal.valueOf(100);

    private final PhanHoiRepository phanHoiRepository;
    private final int windowDays;

    public RecommendationBehaviorReranker(
            PhanHoiRepository phanHoiRepository,
            @Value("${app.recommendation.behavior-window-days:30}") int windowDays) {
        this.phanHoiRepository = phanHoiRepository;
        this.windowDays = windowDays;
    }

    public List<AiRecommendationResponse.Item> rerank(Long profileId,
                                                      List<AiRecommendationResponse.Item> items) {
        if (profileId == null || items == null || items.isEmpty()) {
            return items == null ? List.of() : items;
        }
        List<Long> jobIds = items.stream()
                .filter(Objects::nonNull)
                .map(AiRecommendationResponse.Item::jobId)
                .filter(Objects::nonNull)
                .toList();
        if (jobIds.isEmpty()) {
            return items;
        }

        OffsetDateTime since = OffsetDateTime.now().minusDays(Math.max(windowDays, 0));
        Map<Long, HanhDongPhanHoi> latest = phanHoiRepository.findLatestActions(profileId, jobIds, since);
        Map<Long, Double> similarToPositive = phanHoiRepository
                .findMaxSimilarityToPositiveJobs(profileId, jobIds, since);

        if ((latest == null || latest.isEmpty())
                && (similarToPositive == null || similarToPositive.isEmpty())) {
            return items;
        }

        List<AiRecommendationResponse.Item> reranked = new ArrayList<>(items.size());
        for (AiRecommendationResponse.Item item : items) {
            if (item == null) {
                continue;
            }
            HanhDongPhanHoi action = latest == null ? null : latest.get(item.jobId());
            Double maxSim = similarToPositive == null ? null : similarToPositive.get(item.jobId());
            BigDecimal delta = deltaFor(action, maxSim);
            BigDecimal score = (delta.signum() == 0 || item.score() == null)
                    ? item.score()
                    : clamp(item.score().add(delta));
            reranked.add(withScore(item, score));
        }

        reranked.sort(Comparator
                .comparing(AiRecommendationResponse.Item::score, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AiRecommendationResponse.Item::jobId, Comparator.nullsLast(Comparator.naturalOrder())));
        return reranked;
    }

    /** Chi tiết điều chỉnh điểm hành vi cho một tin gợi ý. */
    public record BehaviorAdjustment(BigDecimal delta, String reasonCode, String reasonLabel) {
    }

    /** Tóm tắt tương tác hành vi trong cửa sổ thời gian và số tin được điều chỉnh. */
    public record BehaviorSummary(
            int windowDays,
            long savedCount,
            long appliedCount,
            long skippedCount,
            long viewedCount,
            int adjustedItemsCount
    ) {
    }

    /** Kết quả xếp hạng lại kèm giải thích từng tin và tóm tắt hành vi. */
    public record RerankResult(
            List<AiRecommendationResponse.Item> items,
            Map<Long, BehaviorAdjustment> adjustments,
            BehaviorSummary summary
    ) {
    }

    public RerankResult rerankWithDetails(Long profileId,
                                          List<AiRecommendationResponse.Item> items) {
        if (profileId == null || items == null || items.isEmpty()) {
            return new RerankResult(
                    items == null ? List.of() : items,
                    Map.of(),
                    new BehaviorSummary(windowDays, 0L, 0L, 0L, 0L, 0));
        }
        List<Long> jobIds = items.stream()
                .filter(Objects::nonNull)
                .map(AiRecommendationResponse.Item::jobId)
                .filter(Objects::nonNull)
                .toList();
        if (jobIds.isEmpty()) {
            return new RerankResult(
                    items,
                    Map.of(),
                    new BehaviorSummary(windowDays, 0L, 0L, 0L, 0L, 0));
        }

        OffsetDateTime since = OffsetDateTime.now().minusDays(Math.max(windowDays, 0));
        Map<Long, HanhDongPhanHoi> latest = phanHoiRepository.findLatestActions(profileId, jobIds, since);
        Map<Long, Double> similarToPositive = phanHoiRepository
                .findMaxSimilarityToPositiveJobs(profileId, jobIds, since);
        PhanHoiRepository.BehaviorSummaryRow summaryRow =
                phanHoiRepository.countRecentBehaviorSummary(profileId, since);
        if (summaryRow == null) {
            summaryRow = PhanHoiRepository.BehaviorSummaryRow.empty();
        }

        if ((latest == null || latest.isEmpty())
                && (similarToPositive == null || similarToPositive.isEmpty())) {
            return new RerankResult(
                    items,
                    Map.of(),
                    new BehaviorSummary(
                            windowDays,
                            summaryRow.savedCount(),
                            summaryRow.appliedCount(),
                            summaryRow.skippedCount(),
                            summaryRow.viewedCount(),
                            0));
        }

        List<AiRecommendationResponse.Item> reranked = new ArrayList<>(items.size());
        Map<Long, BehaviorAdjustment> adjustments = new LinkedHashMap<>();
        int adjustedCount = 0;
        for (AiRecommendationResponse.Item item : items) {
            if (item == null) {
                continue;
            }
            HanhDongPhanHoi action = latest == null ? null : latest.get(item.jobId());
            Double maxSim = similarToPositive == null ? null : similarToPositive.get(item.jobId());
            BehaviorAdjustment adjustment = adjustmentFor(action, maxSim);
            BigDecimal delta = adjustment == null ? BigDecimal.ZERO : adjustment.delta();
            BigDecimal score = (delta.signum() == 0 || item.score() == null)
                    ? item.score()
                    : clamp(item.score().add(delta));
            if (adjustment != null && item.score() != null) {
                adjustments.put(item.jobId(), adjustment);
                adjustedCount++;
            }
            reranked.add(withScore(item, score));
        }

        reranked.sort(Comparator
                .comparing(AiRecommendationResponse.Item::score, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AiRecommendationResponse.Item::jobId, Comparator.nullsLast(Comparator.naturalOrder())));
        return new RerankResult(
                reranked,
                adjustments,
                new BehaviorSummary(
                        windowDays,
                        summaryRow.savedCount(),
                        summaryRow.appliedCount(),
                        summaryRow.skippedCount(),
                        summaryRow.viewedCount(),
                        adjustedCount));
    }

    private static BehaviorAdjustment adjustmentFor(HanhDongPhanHoi action, Double maxSimilarity) {
        if (action == HanhDongPhanHoi.SKIP) {
            return new BehaviorAdjustment(DELTA_SKIP, "SKIPPED", "Đã bỏ qua trước đó (-10đ)");
        }
        if (action == HanhDongPhanHoi.SAVE) {
            return new BehaviorAdjustment(DELTA_SIMILAR_HIGH, "SAVED", "Đã lưu trước đó (+3đ)");
        }
        if (action == HanhDongPhanHoi.APPLY) {
            return new BehaviorAdjustment(DELTA_SIMILAR_HIGH, "APPLIED", "Đã ứng tuyển gần đây (+3đ)");
        }
        if (maxSimilarity != null) {
            if (maxSimilarity >= SIMILARITY_THRESHOLD_HIGH) {
                return new BehaviorAdjustment(
                        DELTA_SIMILAR_HIGH,
                        "SIMILAR_HIGH",
                        "Rất tương đồng với tin bạn đã lưu/ứng tuyển (+3đ)");
            }
            if (maxSimilarity >= SIMILARITY_THRESHOLD_LOW) {
                return new BehaviorAdjustment(
                        DELTA_SIMILAR_LOW,
                        "SIMILAR_MEDIUM",
                        "Tương tự tin bạn đã lưu/ứng tuyển (+2đ)");
            }
        }
        return null;
    }

    private static BigDecimal deltaFor(HanhDongPhanHoi action, Double maxSimilarity) {
        BehaviorAdjustment adjustment = adjustmentFor(action, maxSimilarity);
        return adjustment == null ? BigDecimal.ZERO : adjustment.delta();
    }

    private static BigDecimal clamp(BigDecimal score) {
        return score.max(MIN_SCORE).min(MAX_SCORE);
    }

    private static AiRecommendationResponse.Item withScore(AiRecommendationResponse.Item item,
                                                           BigDecimal score) {
        return new AiRecommendationResponse.Item(
                item.jobId(),
                score,
                item.simSemantic(),
                item.simSkill(),
                item.matchExperience(),
                item.softFactor(),
                item.matchedSkills(),
                item.missingSkills());
    }
}
