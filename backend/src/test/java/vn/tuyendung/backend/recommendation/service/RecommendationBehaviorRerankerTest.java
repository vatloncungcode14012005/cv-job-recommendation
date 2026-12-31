package vn.tuyendung.backend.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;

@ExtendWith(MockitoExtension.class)
class RecommendationBehaviorRerankerTest {

    @Mock
    private PhanHoiRepository phanHoiRepository;

    private RecommendationBehaviorReranker reranker;

    @BeforeEach
    void setUp() {
        reranker = new RecommendationBehaviorReranker(phanHoiRepository, 30);
    }

    @Test
    void keepsUnsavedDemotesSkippedBy10AndBoostsSavedOrSimilarJobs() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "80", List.of("Java")),
                item(8L, "78", List.of("Spring")),
                item(9L, "75", List.of("React")),
                item(10L, "74", List.of("NodeJS")));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.UNSAVE,
                8L, HanhDongPhanHoi.SAVE,
                9L, HanhDongPhanHoi.SKIP));
        when(phanHoiRepository.findMaxSimilarityToPositiveJobs(eq(2L), anyList(), any())).thenReturn(Map.of(
                9L, 0.90,
                10L, 0.70));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        // UNSAVE không bị xóa (vẫn giữ nguyên 80), SAVE +3 -> 81, job 10 tương đồng SAVE/APPLY +2 -> 76, SKIP -10 -> 65 (không cộng tương đồng).
        assertThat(result).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(8L, 7L, 10L, 9L);
        assertThat(result.get(0).score()).isEqualByComparingTo("81");
        assertThat(result.get(1).score()).isEqualByComparingTo("80");
        assertThat(result.get(2).score()).isEqualByComparingTo("76");
        assertThat(result.get(3).score()).isEqualByComparingTo("65");
    }

    @Test
    void appliesSimilarityBoostsOfPlus2AndPlus3ForPositiveJobs() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "50", List.of()),
                item(8L, "50", List.of()),
                item(9L, "50", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.VIEW));
        when(phanHoiRepository.findMaxSimilarityToPositiveJobs(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, 0.72,
                8L, 0.85,
                9L, 0.40));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(8L, 7L, 9L);
        assertThat(result.get(0).score()).isEqualByComparingTo("53");
        assertThat(result.get(1).score()).isEqualByComparingTo("52");
        assertThat(result.get(2).score()).isEqualByComparingTo("50");
    }

    @Test
    void clampsScoresWithinZeroToHundred() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "99", List.of()),
                item(8L, "5", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.APPLY,
                8L, HanhDongPhanHoi.SKIP));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result.get(0).score()).isEqualByComparingTo("100");
        assertThat(result.get(1).score()).isEqualByComparingTo("0");
    }

    @Test
    void keepsItemsWithoutBehaviorAndOrdersTiesByJobIdAscending() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(9L, "80", List.of()),
                item(7L, "80", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                9L, HanhDongPhanHoi.VIEW,
                7L, HanhDongPhanHoi.VIEW));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(7L, 9L);
    }

    @Test
    void returnsItemsUnchangedWhenNoBehaviorData() {
        List<AiRecommendationResponse.Item> items = List.of(item(7L, "80", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of());
        when(phanHoiRepository.findMaxSimilarityToPositiveJobs(eq(2L), anyList(), any())).thenReturn(Map.of());

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result).isSameAs(items);
    }

    @Test
    void skipsRepositoryForEmptyItemsOrNullProfile() {
        assertThat(reranker.rerank(2L, List.of())).isEmpty();
        assertThat(reranker.rerank(null, List.of(item(7L, "80", List.of())))).hasSize(1);

        verifyNoInteractions(phanHoiRepository);
    }

    @Test
    void queriesLatestActionsWithinConfiguredWindow() {
        reranker = new RecommendationBehaviorReranker(phanHoiRepository, 10);
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of());
        when(phanHoiRepository.findMaxSimilarityToPositiveJobs(eq(2L), anyList(), any())).thenReturn(Map.of());

        reranker.rerank(2L, List.of(item(7L, "80", List.of())));

        ArgumentCaptor<OffsetDateTime> since = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(phanHoiRepository).findLatestActions(eq(2L), eq(List.of(7L)), since.capture());
        verify(phanHoiRepository).findMaxSimilarityToPositiveJobs(eq(2L), eq(List.of(7L)), any());
        assertThat(Duration.between(since.getValue(), OffsetDateTime.now()).toDays()).isEqualTo(10);
    }

    @Test
    void rerankWithDetailsReturnsAdjustmentsAndBehaviorSummary() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "80", List.of("Java")),
                item(8L, "75", List.of("Spring")),
                item(9L, "70", List.of("React")));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.SAVE,
                9L, HanhDongPhanHoi.SKIP));
        when(phanHoiRepository.findMaxSimilarityToPositiveJobs(eq(2L), anyList(), any())).thenReturn(Map.of(
                8L, 0.72));
        when(phanHoiRepository.countRecentBehaviorSummary(eq(2L), any()))
                .thenReturn(new PhanHoiRepository.BehaviorSummaryRow(2L, 1L, 1L, 5L));

        RecommendationBehaviorReranker.RerankResult result = reranker.rerankWithDetails(2L, items);

        assertThat(result.items()).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(7L, 8L, 9L);
        assertThat(result.adjustments().get(7L).delta()).isEqualByComparingTo("3");
        assertThat(result.adjustments().get(7L).reasonCode()).isEqualTo("SAVED");
        assertThat(result.adjustments().get(7L).reasonLabel()).contains("+3đ");
        assertThat(result.adjustments().get(8L).delta()).isEqualByComparingTo("2");
        assertThat(result.adjustments().get(8L).reasonCode()).isEqualTo("SIMILAR_MEDIUM");
        assertThat(result.adjustments().get(9L).delta()).isEqualByComparingTo("-10");
        assertThat(result.adjustments().get(9L).reasonCode()).isEqualTo("SKIPPED");
        assertThat(result.summary().windowDays()).isEqualTo(30);
        assertThat(result.summary().savedCount()).isEqualTo(2L);
        assertThat(result.summary().appliedCount()).isEqualTo(1L);
        assertThat(result.summary().skippedCount()).isEqualTo(1L);
        assertThat(result.summary().viewedCount()).isEqualTo(5L);
        assertThat(result.summary().adjustedItemsCount()).isEqualTo(3);
    }

    private static AiRecommendationResponse.Item item(Long jobId, String score, List<String> matched) {
        return new AiRecommendationResponse.Item(
                jobId,
                new BigDecimal(score),
                new BigDecimal("0.8"),
                new BigDecimal("0.7"),
                new BigDecimal("0.6"),
                new BigDecimal("1.0"),
                matched,
                List.of());
    }
}
