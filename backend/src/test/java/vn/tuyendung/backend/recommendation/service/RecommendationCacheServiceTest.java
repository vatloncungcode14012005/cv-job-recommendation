package vn.tuyendung.backend.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;

@ExtendWith(MockitoExtension.class)
class RecommendationCacheServiceTest {

    @Mock
    private RecommendationCacheRepository recommendationCacheRepository;

    private RecommendationCacheService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationCacheService(recommendationCacheRepository, 30);
    }

    @Test
    void returnsEmptyWhenNoValidRow() {
        when(recommendationCacheRepository.findValid(eq(2L), any(OffsetDateTime.class), eq(30)))
                .thenReturn(List.of());

        assertThat(service.findCached(2L)).isEmpty();
    }

    @Test
    void mapsCachedRowsToRecommendationItems() {
        when(recommendationCacheRepository.findValid(eq(2L), any(OffsetDateTime.class), eq(30)))
                .thenReturn(List.of(new CachedRecommendation(
                        7L, new BigDecimal("88.5"), List.of("Java"), List.of("Docker"))));

        Optional<List<AiRecommendationResponse.Item>> cached = service.findCached(2L);

        assertThat(cached).isPresent();
        AiRecommendationResponse.Item item = cached.get().get(0);
        assertThat(item.jobId()).isEqualTo(7L);
        assertThat(item.score()).isEqualByComparingTo("88.5");
        assertThat(item.matchedSkills()).containsExactly("Java");
        assertThat(item.missingSkills()).containsExactly("Docker");
    }

    @Test
    void storesItemsWithTtl() {
        service.store(2L, List.of(
                new AiRecommendationResponse.Item(7L, new BigDecimal("90"), null, null, null, null,
                        List.of("Java"), List.of("Docker"))));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CachedRecommendation>> captor = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<OffsetDateTime> expiresAt = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> now = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(recommendationCacheRepository).replace(
                eq(2L), eq(RecommendationCacheService.MODEL_VERSION), captor.capture(),
                expiresAt.capture(), now.capture());

        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).jobId()).isEqualTo(7L);
        assertThat(expiresAt.getValue()).isAfterOrEqualTo(now.getValue().plusMinutes(29));
    }

    @Test
    void doesNotStoreEmptyList() {
        service.store(2L, List.of());

        verify(recommendationCacheRepository, never()).replace(any(), any(), any(), any(), any());
    }

    @Test
    void expiresAllCaches() {
        when(recommendationCacheRepository.expireAll(any(OffsetDateTime.class))).thenReturn(3);

        assertThat(service.expireAll()).isEqualTo(3);
    }

    @Test
    void ignoresNullProfile() {
        assertThat(service.findCached(null)).isEmpty();
        verify(recommendationCacheRepository, never()).findValid(any(), any(), anyInt());
    }
}
