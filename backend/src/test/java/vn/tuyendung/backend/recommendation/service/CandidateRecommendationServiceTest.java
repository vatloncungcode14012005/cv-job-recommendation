package vn.tuyendung.backend.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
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

@ExtendWith(MockitoExtension.class)
class CandidateRecommendationServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;
    @Mock
    private RecommendationScoringService recommendationScoringService;
    @Mock
    private RecommendationDataRepository recommendationDataRepository;
    @Mock
    private RecommendationCacheService recommendationCacheService;
    @Mock
    private RecommendationCacheRepository recommendationCacheRepository;
    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;
    @Mock
    private EmbeddingRepository embeddingRepository;
    @Mock
    private RecommendationBehaviorReranker behaviorReranker;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private CandidateRecommendationService service;

    @BeforeEach
    void setUp() {
        service = new CandidateRecommendationService(
                hoSoUngVienRepository, recommendationScoringService, recommendationDataRepository,
                recommendationCacheService, recommendationCacheRepository, ketQuaGoiYRepository,
                embeddingRepository, behaviorReranker, eventPublisher);
        lenient().when(behaviorReranker.rerank(anyLong(), anyList()))
                .thenAnswer(invocation -> invocation.getArgument(1));
    }

    @Test
    void returnsProfileFallbackWhenProfileMissing() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());
        when(recommendationDataRepository.findLatestOpenJobs(5))
                .thenReturn(List.of(fallbackJob(10L, "Tin mới")));
        when(recommendationDataRepository.findMostViewedOpenJobs(5))
                .thenReturn(List.of(fallbackJob(11L, "Tin xem nhiều")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isEqualTo(RecommendationResponse.PROFILE_NOT_CONFIRMED);
        assertThat(response.items()).isEmpty();
        assertThat(response.suggestedSkills()).isEmpty();
        assertThat(response.fallbackItems().latestJobs()).extracting("jobId").containsExactly(10L);
        assertThat(response.fallbackItems().mostViewedJobs()).extracting("jobId").containsExactly(11L);
        verifyNoInteractions(recommendationScoringService);
    }

    @Test
    void returnsProfileFallbackWhenProfileNotConfirmed() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.PENDING_CONFIRM)));
        when(recommendationDataRepository.findLatestOpenJobs(5)).thenReturn(List.of());
        when(recommendationDataRepository.findMostViewedOpenJobs(5)).thenReturn(List.of());

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isEqualTo(RecommendationResponse.PROFILE_NOT_CONFIRMED);
        verify(recommendationScoringService, never()).scoreTopCandidates(2L);
    }

    @Test
    void returnsTopItemsAtOrAboveThresholdWithLimit() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "92.4", List.of("Java"), List.of("Docker")),
                item(8L, "50.0", List.of("Spring"), List.of("Kafka")),
                item(9L, "39.9", List.of("React"), List.of("AWS"))));
        when(recommendationDataRepository.findJobSummaries(List.of(7L, 8L))).thenReturn(List.of(
                summary(7L, "Backend Developer", "ACME"),
                summary(8L, "Java Developer", "Beta")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isNull();
        assertThat(response.fallbackItems()).isNull();
        assertThat(response.items()).extracting(RecommendationItemResponse::jobId)
                .containsExactly(7L, 8L);
        assertThat(response.items().get(0).title()).isEqualTo("Backend Developer");
        assertThat(response.items().get(0).company()).isEqualTo("ACME");
        assertThat(response.items().get(0).score()).isEqualByComparingTo("92.4");
        assertThat(response.items().get(0).matchedSkills()).containsExactly("Java");
        assertThat(response.items().get(0).missingSkills()).containsExactly("Docker");
        assertThat(response.items().get(0).deadline()).isEqualTo(LocalDate.parse("2026-12-31"));
    }

    @Test
    void usesCachedItemsAndSkipsScoring() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationCacheService.findCached(2L)).thenReturn(Optional.of(List.of(
                item(7L, "88", List.of("Java"), List.of("Docker")))));
        when(recommendationDataRepository.findJobSummaries(List.of(7L)))
                .thenReturn(List.of(summary(7L, "Backend", "ACME")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.items()).extracting(RecommendationItemResponse::jobId).containsExactly(7L);
        assertThat(response.items().get(0).missingSkills()).containsExactly("Docker");
        verifyNoInteractions(recommendationScoringService);
        verify(recommendationCacheService, never()).store(any(), any());
    }

    @Test
    void storesComputedItemsInCacheRegardlessOfRequestedLimit() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "90", List.of(), List.of()),
                item(8L, "80", List.of(), List.of()),
                item(9L, "70", List.of(), List.of())));
        when(recommendationDataRepository.findJobSummaries(List.of(7L, 8L))).thenReturn(List.of(
                summary(7L, "A", "ACME"),
                summary(8L, "B", "Beta")));

        service.getRecommendations(1L, 2, true);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AiRecommendationResponse.Item>> captor = ArgumentCaptor.forClass(List.class);
        verify(recommendationCacheService).store(eq(2L), captor.capture());
        assertThat(captor.getValue()).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(7L, 8L, 9L);
    }

    @Test
    void doesNotWriteCacheWhenAiFails() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L))
                .thenThrow(new AiRecommendationException("AI lỗi"));
        when(recommendationDataRepository.findLatestOpenJobs(5)).thenReturn(List.of());

        service.getRecommendations(1L, 10, true);

        verify(recommendationCacheService, never()).store(any(), any());
    }

    @Test
    void hidesMissingSkillsWhenRequested() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L))
                .thenReturn(List.of(item(7L, "80", List.of("Java"), List.of("Docker"))));
        when(recommendationDataRepository.findJobSummaries(List.of(7L)))
                .thenReturn(List.of(summary(7L, "Backend", "ACME")));

        RecommendationResponse response = service.getRecommendations(1L, 10, false);

        assertThat(response.items().get(0).matchedSkills()).containsExactly("Java");
        assertThat(response.items().get(0).missingSkills()).isEmpty();
    }

    @Test
    void appliesRequestedLimitBeforeFetchingSummaries() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "90", List.of(), List.of()),
                item(8L, "80", List.of(), List.of()),
                item(9L, "70", List.of(), List.of())));
        when(recommendationDataRepository.findJobSummaries(List.of(7L, 8L))).thenReturn(List.of(
                summary(7L, "A", "ACME"),
                summary(8L, "B", "Beta")));

        RecommendationResponse response = service.getRecommendations(1L, 2, true);

        assertThat(response.items()).extracting(RecommendationItemResponse::jobId)
                .containsExactly(7L, 8L);
    }

    @Test
    void appliesBehavioralRerankingBeforeLimit() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "90", List.of(), List.of()),
                item(8L, "80", List.of(), List.of())));
        when(behaviorReranker.rerank(eq(2L), anyList())).thenReturn(List.of(
                item(8L, "88", List.of(), List.of()),
                item(7L, "70", List.of(), List.of())));
        when(recommendationDataRepository.findJobSummaries(List.of(8L, 7L))).thenReturn(List.of(
                summary(8L, "B", "Beta"),
                summary(7L, "A", "ACME")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.items()).extracting(RecommendationItemResponse::jobId)
                .containsExactly(8L, 7L);
        assertThat(response.items().get(0).score()).isEqualByComparingTo("88");
    }

    @Test
    void returnsNoMatchWhenRerankerPushesAllItemsBelow40Threshold() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L))
                .thenReturn(List.of(item(7L, "55", List.of(), List.of("Docker"))));
        when(behaviorReranker.rerank(eq(2L), anyList()))
                .thenReturn(List.of(item(7L, "35", List.of(), List.of("Docker"))));
        when(recommendationDataRepository.findLatestOpenJobs(5)).thenReturn(List.of());

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isEqualTo(RecommendationResponse.NO_MATCH);
        assertThat(response.items()).isEmpty();
        verify(recommendationDataRepository, never()).findJobSummaries(any());
    }

    @Test
    void reranksBeforeThresholdAndTop10CutoffSoDemotedJobIsExcludedAndPromotedJobEnters() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        List<AiRecommendationResponse.Item> rawScored = List.of(
                item(1L, "55", List.of(), List.of()),
                item(2L, "48", List.of(), List.of()),
                item(3L, "60", List.of(), List.of()));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(rawScored);
        when(behaviorReranker.rerank(2L, rawScored)).thenReturn(List.of(
                item(3L, "60", List.of(), List.of()),
                item(2L, "51", List.of(), List.of()),
                item(1L, "39", List.of(), List.of())));
        when(recommendationDataRepository.findJobSummaries(List.of(3L, 2L))).thenReturn(List.of(
                summary(3L, "Job 3", "ACME"),
                summary(2L, "Job 2", "Beta")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.items()).extracting(RecommendationItemResponse::jobId)
                .containsExactly(3L, 2L);
        assertThat(response.items().get(1).score()).isEqualByComparingTo("51");
    }

    @Test
    void returnsNoMatchFallbackWithSuggestedSkills() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "39", List.of(), List.of("Docker", "Kafka")),
                item(8L, "30", List.of(), List.of("docker", "AWS"))));
        when(recommendationDataRepository.findLatestOpenJobs(5))
                .thenReturn(List.of(fallbackJob(10L, "Tin mới")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isEqualTo(RecommendationResponse.NO_MATCH);
        assertThat(response.items()).isEmpty();
        assertThat(response.fallbackItems().latestJobs()).hasSize(1);
        assertThat(response.fallbackItems().mostViewedJobs()).isNull();
        assertThat(response.suggestedSkills()).containsExactly("Docker", "AWS", "Kafka");
        verify(recommendationDataRepository, never()).findMostViewedOpenJobs(5);
    }

    @Test
    void returnsNoMatchFallbackWhenAiFails() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L))
                .thenThrow(new AiRecommendationException("AI lỗi"));
        when(recommendationDataRepository.findLatestOpenJobs(5)).thenReturn(List.of());

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.fallback()).isEqualTo(RecommendationResponse.NO_MATCH);
        assertThat(response.suggestedSkills()).isEmpty();
    }

    @Test
    void rejectsLimitOutsideAllowedRange() {
        assertThatThrownBy(() -> service.getRecommendations(1L, 0, true))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("1 đến 10");
        assertThatThrownBy(() -> service.getRecommendations(1L, 11, true))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("1 đến 10");
        verifyNoInteractions(hoSoUngVienRepository, recommendationScoringService, recommendationDataRepository);
    }

    @Test
    void refreshExpiresCacheAndScoresImmediatelyWhenVectorExists() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(embeddingRepository.existsByProfileId(2L)).thenReturn(true);
        List<AiRecommendationResponse.Item> scored = List.of(item(7L, "88", List.of("Java"), List.of()));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(scored);

        RecommendationRefreshResponse response = service.refreshRecommendations(1L);

        assertThat(response.profileId()).isEqualTo(2L);
        assertThat(response.status()).isEqualTo("QUEUED");
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(2L), any(OffsetDateTime.class));
        verify(recommendationCacheService).store(2L, scored);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void refreshPublishesVectorEventWhenEmbeddingMissing() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(embeddingRepository.existsByProfileId(2L)).thenReturn(false);

        RecommendationRefreshResponse response = service.refreshRecommendations(1L);

        assertThat(response.profileId()).isEqualTo(2L);
        verify(eventPublisher).publishEvent(any(ProfileVectorRequestedEvent.class));
        verifyNoInteractions(recommendationScoringService);
    }

    @Test
    void refreshRejectsUnconfirmedProfileWith409() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.PENDING_CONFIRM)));

        assertThatThrownBy(() -> service.refreshRecommendations(1L))
                .isInstanceOf(AuthException.class)
                .extracting("code")
                .isEqualTo("PROFILE_NOT_CONFIRMED");
    }

    @Test
    void getStatusReturnsReadyWhenValidCacheExists() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(embeddingRepository.existsByProfileId(2L)).thenReturn(true);
        OffsetDateTime generatedAt = OffsetDateTime.now().minusMinutes(10);
        OffsetDateTime expiresAt = OffsetDateTime.now().plusHours(23);
        when(recommendationCacheRepository.findLatestMeta(eq(2L), any(OffsetDateTime.class)))
                .thenReturn(Optional.of(new RecommendationCacheRepository.CacheMeta(generatedAt, expiresAt, 5)));

        RecommendationStatusResponse status = service.getStatus(1L);

        assertThat(status.profileStatus()).isEqualTo("CONFIRMED");
        assertThat(status.hasVector()).isTrue();
        assertThat(status.status()).isEqualTo("READY");
        assertThat(status.cachedCount()).isEqualTo(5);
    }

    @Test
    void getStatusReturnsNoProfileWhenMissing() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        RecommendationStatusResponse status = service.getStatus(1L);

        assertThat(status.status()).isEqualTo("NO_PROFILE");
        assertThat(status.hasVector()).isFalse();
    }

    @Test
    void propagatesBehaviorAdjustmentsAndInsightToResponse() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(TrangThaiHoSo.CONFIRMED)));
        when(recommendationScoringService.scoreTopCandidates(2L)).thenReturn(List.of(
                item(7L, "80", List.of("Java"), List.of()),
                item(8L, "70", List.of("Spring"), List.of("Docker"))));
        when(behaviorReranker.rerankWithDetails(eq(2L), anyList())).thenReturn(
                new RecommendationBehaviorReranker.RerankResult(
                        List.of(
                                item(7L, "83", List.of("Java"), List.of()),
                                item(8L, "72", List.of("Spring"), List.of("Docker"))),
                        Map.of(
                                7L, new RecommendationBehaviorReranker.BehaviorAdjustment(
                                        BigDecimal.valueOf(3), "SAVED", "Đã lưu trước đó (+3đ)"),
                                8L, new RecommendationBehaviorReranker.BehaviorAdjustment(
                                        BigDecimal.valueOf(2), "SIMILAR_MEDIUM", "Tương tự tin bạn đã lưu/ứng tuyển (+2đ)")),
                        new RecommendationBehaviorReranker.BehaviorSummary(30, 1L, 1L, 2L, 4L, 2)));
        when(recommendationDataRepository.findJobSummaries(List.of(7L, 8L))).thenReturn(List.of(
                summary(7L, "Backend Java", "ACME"),
                summary(8L, "Spring Engineer", "Beta")));

        RecommendationResponse response = service.getRecommendations(1L, 10, true);

        assertThat(response.items().get(0).behaviorDelta()).isEqualByComparingTo("3");
        assertThat(response.items().get(0).behaviorReason()).isEqualTo("Đã lưu trước đó (+3đ)");
        assertThat(response.items().get(1).behaviorDelta()).isEqualByComparingTo("2");
        assertThat(response.behaviorInsight()).isNotNull();
        assertThat(response.behaviorInsight().windowDays()).isEqualTo(30);
        assertThat(response.behaviorInsight().savedCount()).isEqualTo(1L);
        assertThat(response.behaviorInsight().appliedCount()).isEqualTo(1L);
        assertThat(response.behaviorInsight().skippedCount()).isEqualTo(2L);
        assertThat(response.behaviorInsight().adjustedItemsCount()).isEqualTo(2);
    }

    private static HoSoUngVien profile(TrangThaiHoSo status) {
        HoSoUngVien profile = new HoSoUngVien();
        profile.setProfileId(2L);
        profile.setProfileStatus(status);
        return profile;
    }

    private static AiRecommendationResponse.Item item(
            Long jobId, String score, List<String> matched, List<String> missing) {
        return new AiRecommendationResponse.Item(
                jobId,
                new BigDecimal(score),
                new BigDecimal("0.8"),
                new BigDecimal("0.7"),
                new BigDecimal("0.6"),
                new BigDecimal("1.0"),
                matched,
                missing);
    }

    private static JobSummaryData summary(Long jobId, String title, String company) {
        return new JobSummaryData(jobId, title, company, LocalDate.parse("2026-12-31"));
    }

    private static FallbackJobData fallbackJob(Long jobId, String title) {
        return new FallbackJobData(
                jobId, title, "ACME", "Ha Noi",
                BigDecimal.valueOf(10_000_000), BigDecimal.valueOf(20_000_000),
                LocalDate.parse("2026-12-31"));
    }
}
