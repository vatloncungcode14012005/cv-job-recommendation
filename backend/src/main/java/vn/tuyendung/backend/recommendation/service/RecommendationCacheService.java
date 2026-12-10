package vn.tuyendung.backend.recommendation.service;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;

/**
 * M17/FR-24 — cache Top-10 gợi ý của hồ sơ đã xác nhận trong {@code ket_qua_goi_y} để
 * không gọi Recommendation Engine ở mỗi lần mở trang. Cache hết hạn sau
 * {@code RECO_CACHE_TTL_MINUTES} phút và bị đánh dấu hết hạn ngay khi hồ sơ/CV đổi
 * (M7, M11) hoặc có tin mới được duyệt và phân tích xong.
 */
@Service
public class RecommendationCacheService {

    static final String MODEL_VERSION = "paraphrase-multilingual-MiniLM-L12-v2";
    static final int MAX_CACHED = 30;

    private static final Logger log = LoggerFactory.getLogger(RecommendationCacheService.class);

    private final RecommendationCacheRepository recommendationCacheRepository;
    private final Duration ttl;

    public RecommendationCacheService(
            RecommendationCacheRepository recommendationCacheRepository,
            @Value("${app.recommendation.cache-ttl-minutes:30}") long ttlMinutes) {
        this.recommendationCacheRepository = recommendationCacheRepository;
        this.ttl = Duration.ofMinutes(ttlMinutes);
    }

    /**
     * Đọc gợi ý còn hạn của hồ sơ. Trả {@link Optional#empty()} khi cache trống hoặc đã hết hạn
     * để nơi gọi tính lại từ đầu.
     */
    public Optional<List<AiRecommendationResponse.Item>> findCached(Long profileId) {
        if (profileId == null) {
            return Optional.empty();
        }
        List<CachedRecommendation> cached = recommendationCacheRepository.findValid(
                profileId, OffsetDateTime.now(), MAX_CACHED);
        if (cached.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(cached.stream()
                .map(row -> new AiRecommendationResponse.Item(
                        row.jobId(),
                        row.score(),
                        null,
                        null,
                        null,
                        null,
                        row.matchedSkills(),
                        row.missingSkills()))
                .toList());
    }

    /** Ghi đè cache bằng gợi ý vừa chấm; danh sách rỗng thì không ghi để lần sau tính lại. */
    public void store(Long profileId, List<AiRecommendationResponse.Item> items) {
        if (profileId == null || items == null || items.isEmpty()) {
            return;
        }
        List<CachedRecommendation> rows = items.stream()
                .filter(item -> item != null && item.jobId() != null && item.score() != null)
                .limit(MAX_CACHED)
                .map(item -> new CachedRecommendation(
                        item.jobId(),
                        item.score(),
                        item.matchedSkills() == null ? List.of() : item.matchedSkills(),
                        item.missingSkills() == null ? List.of() : item.missingSkills()))
                .toList();
        if (rows.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now();
        recommendationCacheRepository.replace(profileId, MODEL_VERSION, rows, now.plus(ttl), now);
    }

    /**
     * Hết hạn cache của mọi ứng viên khi có tin mới được duyệt và phân tích xong (FR-24).
     * Lần mở gợi ý kế tiếp sẽ tính lại và có thể gồm tin mới.
     */
    public int expireAll() {
        int expired = recommendationCacheRepository.expireAll(OffsetDateTime.now());
        if (expired > 0) {
            log.info("Đánh dấu {} gợi ý đã lưu là hết hạn sau khi có tin mới được duyệt.", expired);
        }
        return expired;
    }
}
