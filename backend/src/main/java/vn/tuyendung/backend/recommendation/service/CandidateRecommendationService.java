package vn.tuyendung.backend.recommendation.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationFallbackJobResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationItemResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationRefreshResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.RecommendationStatusResponse;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.FallbackJobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSummaryData;

/**
 * M16/FR-21, FR-22, UC-10 — dựng phản hồi {@code GET /candidates/me/recommendations}:
 * Top-10 tin có điểm ≥ 40%, kèm kỹ năng khớp/thiếu; nhánh dự phòng khi hồ sơ chưa xác nhận
 * (E1) hoặc không tin nào đạt ngưỡng (E2). M17/FR-24 đọc cache {@code ket_qua_goi_y} trước
 * khi gọi Recommendation Engine và ghi lại kết quả vừa chấm.
 */
@Service
public class CandidateRecommendationService {

    private static final Logger log = LoggerFactory.getLogger(CandidateRecommendationService.class);

    static final BigDecimal MATCH_THRESHOLD = BigDecimal.valueOf(40);
    static final int MAX_LIMIT = 10;
    static final int FALLBACK_JOB_LIMIT = 5;
    static final int SUGGESTED_SKILL_LIMIT = 5;

    private final HoSoUngVienRepository hoSoUngVienRepository;
    private final RecommendationScoringService recommendationScoringService;
    private final RecommendationDataRepository recommendationDataRepository;
    private final RecommendationCacheService recommendationCacheService;
    private final RecommendationCacheRepository recommendationCacheRepository;
    private final KetQuaGoiYRepository ketQuaGoiYRepository;
    private final EmbeddingRepository embeddingRepository;
    private final RecommendationBehaviorReranker behaviorReranker;
    private final ApplicationEventPublisher eventPublisher;

    public CandidateRecommendationService(
            HoSoUngVienRepository hoSoUngVienRepository,
            RecommendationScoringService recommendationScoringService,
            RecommendationDataRepository recommendationDataRepository,
            RecommendationCacheService recommendationCacheService,
            RecommendationCacheRepository recommendationCacheRepository,
            KetQuaGoiYRepository ketQuaGoiYRepository,
            EmbeddingRepository embeddingRepository,
            RecommendationBehaviorReranker behaviorReranker,
            ApplicationEventPublisher eventPublisher) {
        this.hoSoUngVienRepository = hoSoUngVienRepository;
        this.recommendationScoringService = recommendationScoringService;
        this.recommendationDataRepository = recommendationDataRepository;
        this.recommendationCacheService = recommendationCacheService;
        this.recommendationCacheRepository = recommendationCacheRepository;
        this.ketQuaGoiYRepository = ketQuaGoiYRepository;
        this.embeddingRepository = embeddingRepository;
        this.behaviorReranker = behaviorReranker;
        this.eventPublisher = eventPublisher;
    }

    public RecommendationResponse getRecommendations(Long accountId, int limit, boolean includeMissingSkills) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "AUTH_VALIDATION_ERROR",
                    "Số lượng gợi ý phải từ 1 đến " + MAX_LIMIT + ".");
        }

        Optional<HoSoUngVien> profile = hoSoUngVienRepository.findByTaiKhoanAccountId(accountId)
                .filter(p -> p.getDeletedAt() == null);
        if (profile.isEmpty() || profile.get().getProfileStatus() != TrangThaiHoSo.CONFIRMED) {
            return profileNotConfirmed();
        }

        Long profileId = profile.get().getProfileId();
        Optional<List<AiRecommendationResponse.Item>> cached = recommendationCacheService.findCached(profileId);
        List<AiRecommendationResponse.Item> scored;
        if (cached.isPresent()) {
            scored = cached.get();
        } else {
            try {
                scored = recommendationScoringService.scoreTopCandidates(profileId);
            } catch (AiRecommendationException exception) {
                log.warn("Không chấm được điểm gợi ý cho hồ sơ {}: {}", profileId, exception.getMessage());
                return noMatch(List.of());
            }
        }

        if (scored.isEmpty()) {
            return noMatch(scored);
        }

        // Cache giữ trọn nhóm Top-30 điểm nội dung để re-ranking trên cache hit vẫn đôn được tin hạng dưới lên.
        if (cached.isEmpty()) {
            recommendationCacheService.store(profileId, scored);
        }

        // Re-ranking hành vi (M34, §1.1.6) chạy TRƯỚC khi lọc ngưỡng BR-09 (≥ 40%) và cắt Top-10.
        RecommendationBehaviorReranker.RerankResult rerankResult =
                behaviorReranker.rerankWithDetails(profileId, scored);
        List<AiRecommendationResponse.Item> reranked;
        Map<Long, RecommendationBehaviorReranker.BehaviorAdjustment> adjustments;
        RecommendationBehaviorReranker.BehaviorSummary behaviorSummary;
        if (rerankResult != null) {
            reranked = rerankResult.items();
            adjustments = rerankResult.adjustments() == null ? Map.of() : rerankResult.adjustments();
            behaviorSummary = rerankResult.summary();
        } else {
            reranked = behaviorReranker.rerank(profileId, scored);
            adjustments = Map.of();
            behaviorSummary = null;
        }
        List<AiRecommendationResponse.Item> matchedAll = reranked.stream()
                .filter(item -> item != null && item.score() != null
                        && item.score().compareTo(MATCH_THRESHOLD) >= 0)
                .limit(MAX_LIMIT)
                .toList();

        if (matchedAll.isEmpty()) {
            return noMatch(scored);
        }

        List<AiRecommendationResponse.Item> matched = matchedAll.stream()
                .limit(limit)
                .toList();

        List<Long> jobIds = matched.stream().map(AiRecommendationResponse.Item::jobId).toList();
        Map<Long, JobSummaryData> summaries = recommendationDataRepository.findJobSummaries(jobIds).stream()
                .collect(Collectors.toMap(
                        JobSummaryData::jobId, summary -> summary, (left, right) -> left));

        List<RecommendationItemResponse> items = new ArrayList<>();
        int displayedAdjustedCount = 0;
        for (AiRecommendationResponse.Item item : matched) {
            JobSummaryData summary = summaries.get(item.jobId());
            if (summary == null) {
                continue;
            }
            RecommendationBehaviorReranker.BehaviorAdjustment adjustment = adjustments.get(item.jobId());
            if (adjustment != null && adjustment.delta() != null && adjustment.delta().signum() != 0) {
                displayedAdjustedCount++;
            }
            items.add(new RecommendationItemResponse(
                    item.jobId(),
                    summary.title(),
                    summary.company(),
                    item.score(),
                    nullToEmpty(item.matchedSkills()),
                    includeMissingSkills ? nullToEmpty(item.missingSkills()) : List.of(),
                    summary.deadline(),
                    adjustment == null ? null : adjustment.delta(),
                    adjustment == null ? null : adjustment.reasonLabel()));
        }

        RecommendationResponse.BehaviorInsight behaviorInsight = behaviorSummary == null
                ? null
                : new RecommendationResponse.BehaviorInsight(
                        behaviorSummary.windowDays(),
                        behaviorSummary.savedCount(),
                        behaviorSummary.appliedCount(),
                        behaviorSummary.skippedCount(),
                        behaviorSummary.viewedCount(),
                        displayedAdjustedCount);

        return new RecommendationResponse(
                OffsetDateTime.now(),
                null,
                items,
                null,
                List.of(),
                behaviorInsight);
    }

    /**
     * FR-24 — buộc tính lại gợi ý cho ứng viên đã xác nhận hồ sơ: hết hạn cache cũ,
     * sinh vector nếu thiếu hoặc chấm lại ngay nếu đã có vector. Hồ sơ chưa xác nhận trả 409.
     */
    @Transactional
    public RecommendationRefreshResponse refreshRecommendations(Long accountId) {
        HoSoUngVien profile = hoSoUngVienRepository.findByTaiKhoanAccountId(accountId)
                .filter(p -> p.getDeletedAt() == null)
                .filter(p -> p.getProfileStatus() == TrangThaiHoSo.CONFIRMED)
                .orElseThrow(() -> new AuthException(HttpStatus.CONFLICT, "PROFILE_NOT_CONFIRMED",
                        "Bạn cần xác nhận hồ sơ để nhận gợi ý phù hợp."));

        Long profileId = profile.getProfileId();
        OffsetDateTime now = OffsetDateTime.now();
        ketQuaGoiYRepository.danhDauCanTinhLai(profileId, now);

        if (!embeddingRepository.existsByProfileId(profileId)) {
            eventPublisher.publishEvent(new ProfileVectorRequestedEvent(profileId));
        } else {
            try {
                List<AiRecommendationResponse.Item> scored = recommendationScoringService.scoreTopCandidates(profileId);
                recommendationCacheService.store(profileId, scored);
            } catch (AiRecommendationException exception) {
                log.warn("Làm mới gợi ý cho profile_id={} chưa hoàn tất: {}", profileId, exception.getMessage());
            }
        }
        return new RecommendationRefreshResponse(profileId, "QUEUED", now);
    }

    /** FR-24 — trạng thái và thời điểm tính gợi ý gần nhất. */
    @Transactional(readOnly = true)
    public RecommendationStatusResponse getStatus(Long accountId) {
        Optional<HoSoUngVien> profileOpt = hoSoUngVienRepository.findByTaiKhoanAccountId(accountId)
                .filter(p -> p.getDeletedAt() == null);
        if (profileOpt.isEmpty()) {
            return new RecommendationStatusResponse(null, false, "NO_PROFILE", null, null, 0L);
        }
        HoSoUngVien profile = profileOpt.get();
        Long profileId = profile.getProfileId();
        boolean hasVector = embeddingRepository.existsByProfileId(profileId);
        if (profile.getProfileStatus() != TrangThaiHoSo.CONFIRMED) {
            return new RecommendationStatusResponse(
                    profile.getProfileStatus().name(), hasVector, "PROFILE_NOT_CONFIRMED", null, null, 0L);
        }
        OffsetDateTime now = OffsetDateTime.now();
        Optional<RecommendationCacheRepository.CacheMeta> meta =
                recommendationCacheRepository.findLatestMeta(profileId, now);
        if (meta.isEmpty()) {
            return new RecommendationStatusResponse(
                    profile.getProfileStatus().name(), hasVector, "STALE", null, null, 0L);
        }
        RecommendationCacheRepository.CacheMeta info = meta.get();
        String status = info.validCount() > 0 ? "READY" : "STALE";
        return new RecommendationStatusResponse(
                profile.getProfileStatus().name(),
                hasVector,
                status,
                info.generatedAt(),
                info.expiresAt(),
                info.validCount());
    }

    private RecommendationResponse profileNotConfirmed() {
        List<RecommendationFallbackJobResponse> latest = findLatestJobs();
        List<RecommendationFallbackJobResponse> mostViewed = recommendationDataRepository
                .findMostViewedOpenJobs(FALLBACK_JOB_LIMIT).stream()
                .map(CandidateRecommendationService::toFallbackJob)
                .toList();
        return new RecommendationResponse(
                OffsetDateTime.now(),
                RecommendationResponse.PROFILE_NOT_CONFIRMED,
                List.of(),
                new RecommendationResponse.FallbackItems(latest, mostViewed),
                List.of());
    }

    private RecommendationResponse noMatch(List<AiRecommendationResponse.Item> scored) {
        return new RecommendationResponse(
                OffsetDateTime.now(),
                RecommendationResponse.NO_MATCH,
                List.of(),
                new RecommendationResponse.FallbackItems(findLatestJobs(), null),
                suggestedSkills(scored));
    }

    private List<RecommendationFallbackJobResponse> findLatestJobs() {
        return recommendationDataRepository.findLatestOpenJobs(FALLBACK_JOB_LIMIT).stream()
                .map(CandidateRecommendationService::toFallbackJob)
                .toList();
    }

    /**
     * Kỹ năng nên bổ sung khi không tin nào đạt ngưỡng: đếm kỹ năng thiếu trong Top-30,
     * bỏ dấu để gộp biến thể, sắp giảm dần theo số lần xuất hiện.
     */
    static List<String> suggestedSkills(List<AiRecommendationResponse.Item> scored) {
        Map<String, String> displayNames = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (AiRecommendationResponse.Item item : scored) {
            if (item == null || item.missingSkills() == null) {
                continue;
            }
            for (String skill : item.missingSkills()) {
                String name = skill == null ? "" : skill.strip();
                if (name.isEmpty()) {
                    continue;
                }
                String key = RecommendationScoringService.normalize(name).replace(" ", "");
                displayNames.putIfAbsent(key, name);
                counts.merge(key, 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(SUGGESTED_SKILL_LIMIT)
                .map(entry -> displayNames.get(entry.getKey()))
                .toList();
    }

    private static RecommendationFallbackJobResponse toFallbackJob(FallbackJobData job) {
        return new RecommendationFallbackJobResponse(
                job.jobId(),
                job.title(),
                job.company(),
                job.location(),
                job.salaryMin(),
                job.salaryMax(),
                job.deadline());
    }

    private static List<String> nullToEmpty(List<String> values) {
        return values == null ? List.of() : values;
    }
}
