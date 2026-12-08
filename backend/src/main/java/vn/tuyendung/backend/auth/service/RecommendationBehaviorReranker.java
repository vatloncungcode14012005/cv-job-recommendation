package vn.tuyendung.backend.auth.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import vn.tuyendung.backend.auth.dto.AiRecommendationResponse;
import vn.tuyendung.backend.auth.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.auth.repository.PhanHoiRepository;

/**
 * Re-ranking nhẹ theo hành vi (M34 → M16/M17, FR-24) — sau khi đã có danh sách tin đạt ngưỡng
 * từ bộ máy nội dung, điều chỉnh điểm theo sự kiện phản hồi gần nhất của ứng viên để thứ tự phù
 * hợp với quan tâm thực tế: {@code SAVE}/{@code APPLY} nâng nhẹ, {@code VIEW} nâng rất nhẹ,
 * {@code SKIP} hạ nhẹ, {@code UNSAVE} loại khỏi danh sách. Điểm luôn giữ trong 0–100 và thứ tự
 * sau điều chỉnh giảm dần (hoà thì {@code job_id} tăng dần) để ổn định.
 *
 * Cache Top-10 vẫn lưu điểm nội dung; re-ranking chạy mỗi lần đọc nên phản ánh hành vi mới nhất.
 */
@Service
public class RecommendationBehaviorReranker {

    static final BigDecimal DELTA_APPLY = BigDecimal.valueOf(10);
    static final BigDecimal DELTA_SAVE = BigDecimal.valueOf(8);
    static final BigDecimal DELTA_VIEW = BigDecimal.valueOf(2);
    static final BigDecimal DELTA_SKIP = BigDecimal.valueOf(-8);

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
        if (latest.isEmpty()) {
            return items;
        }

        List<AiRecommendationResponse.Item> reranked = new ArrayList<>();
        for (AiRecommendationResponse.Item item : items) {
            if (item == null) {
                continue;
            }
            HanhDongPhanHoi action = latest.get(item.jobId());
            if (action == HanhDongPhanHoi.UNSAVE) {
                continue;
            }
            BigDecimal delta = deltaFor(action);
            BigDecimal score = delta.signum() == 0 ? item.score() : clamp(item.score().add(delta));
            reranked.add(withScore(item, score));
        }

        reranked.sort(Comparator
                .comparing(AiRecommendationResponse.Item::score, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AiRecommendationResponse.Item::jobId, Comparator.nullsLast(Comparator.naturalOrder())));
        return reranked;
    }

    private static BigDecimal deltaFor(HanhDongPhanHoi action) {
        if (action == null) {
            return BigDecimal.ZERO;
        }
        return switch (action) {
            case APPLY -> DELTA_APPLY;
            case SAVE -> DELTA_SAVE;
            case VIEW -> DELTA_VIEW;
            case SKIP -> DELTA_SKIP;
            case UNSAVE -> BigDecimal.ZERO;
        };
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
