package vn.tuyendung.backend.auth.service;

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

import vn.tuyendung.backend.auth.dto.AiRecommendationResponse;
import vn.tuyendung.backend.auth.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.auth.repository.PhanHoiRepository;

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
    void boostsSavedDemotesSkippedAndDropsUnsaved() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "80", List.of("Java")),
                item(8L, "78", List.of("Spring")),
                item(9L, "75", List.of("React")));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.UNSAVE,
                8L, HanhDongPhanHoi.SAVE,
                9L, HanhDongPhanHoi.SKIP));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(8L, 9L);
        assertThat(result.get(0).score()).isEqualByComparingTo("86");
        assertThat(result.get(0).matchedSkills()).containsExactly("Spring");
        assertThat(result.get(1).score()).isEqualByComparingTo("67");
    }

    @Test
    void appliesApplyAndViewDeltasThenSortsDescending() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "50", List.of()),
                item(8L, "50", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.VIEW,
                8L, HanhDongPhanHoi.APPLY));

        List<AiRecommendationResponse.Item> result = reranker.rerank(2L, items);

        assertThat(result).extracting(AiRecommendationResponse.Item::jobId)
                .containsExactly(8L, 7L);
        assertThat(result.get(0).score()).isEqualByComparingTo("60");
        assertThat(result.get(1).score()).isEqualByComparingTo("52");
    }

    @Test
    void clampsScoresWithinZeroToHundred() {
        List<AiRecommendationResponse.Item> items = List.of(
                item(7L, "96", List.of()),
                item(8L, "5", List.of()));
        when(phanHoiRepository.findLatestActions(eq(2L), anyList(), any())).thenReturn(Map.of(
                7L, HanhDongPhanHoi.SAVE,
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

        reranker.rerank(2L, List.of(item(7L, "80", List.of())));

        ArgumentCaptor<OffsetDateTime> since = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(phanHoiRepository).findLatestActions(eq(2L), eq(List.of(7L)), since.capture());
        assertThat(Duration.between(since.getValue(), OffsetDateTime.now()).toDays()).isEqualTo(10);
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
