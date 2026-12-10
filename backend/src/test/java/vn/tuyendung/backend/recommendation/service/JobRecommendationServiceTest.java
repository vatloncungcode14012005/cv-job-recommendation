package vn.tuyendung.backend.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.recommendation.dto.JobCandidate;
import vn.tuyendung.backend.recommendation.repository.JobRecommendationRepository;

@ExtendWith(MockitoExtension.class)
class JobRecommendationServiceTest {

    @Mock
    private JobRecommendationRepository jobRecommendationRepository;

    private JobRecommendationService service;

    @BeforeEach
    void setUp() {
        service = new JobRecommendationService(jobRecommendationRepository);
    }

    @Test
    void findTopCandidatesQueriesWithProfileVectorAndThirtyLimit() {
        String vector = "[0.01,0.02]";
        List<JobCandidate> candidates = List.of(
                new JobCandidate(11L, 0.91),
                new JobCandidate(22L, 0.85));
        when(jobRecommendationRepository.findProfileVectorLiteral(7L)).thenReturn(Optional.of(vector));
        when(jobRecommendationRepository.findTopJobCandidates(vector, 7L, 30)).thenReturn(candidates);

        List<JobCandidate> result = service.findTopCandidates(7L);

        assertThat(result).containsExactlyElementsOf(candidates);
        verify(jobRecommendationRepository).findTopJobCandidates(vector, 7L, 30);
    }

    @Test
    void findTopCandidatesReturnsEmptyWhenProfileVectorMissing() {
        when(jobRecommendationRepository.findProfileVectorLiteral(7L)).thenReturn(Optional.empty());

        assertThat(service.findTopCandidates(7L)).isEmpty();
        verifyNoMoreInteractions(jobRecommendationRepository);
    }

    @Test
    void findTopCandidatesReturnsEmptyWhenProfileIdNull() {
        assertThat(service.findTopCandidates(null)).isEmpty();
        verifyNoInteractions(jobRecommendationRepository);
    }

    @Test
    void findTopCandidatesReturnsEmptyWhenNoJobMatchesHardFilters() {
        when(jobRecommendationRepository.findProfileVectorLiteral(7L)).thenReturn(Optional.of("[0.01,0.02]"));
        when(jobRecommendationRepository.findTopJobCandidates("[0.01,0.02]", 7L, 30)).thenReturn(List.of());

        assertThat(service.findTopCandidates(7L)).isEmpty();
    }
}
