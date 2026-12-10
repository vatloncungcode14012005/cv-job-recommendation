package vn.tuyendung.backend.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationRequest;
import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.recommendation.dto.JobCandidate;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.CandidateSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.ExperienceData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.ProfileData;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;

@ExtendWith(MockitoExtension.class)
class RecommendationScoringServiceTest {

    @Mock
    private JobRecommendationService jobRecommendationService;
    @Mock
    private RecommendationDataRepository recommendationDataRepository;
    @Mock
    private SkillCatalogRepository skillCatalogRepository;
    @Mock
    private EmbeddingRepository embeddingRepository;
    @Mock
    private AiRecommendationClient aiRecommendationClient;

    private RecommendationScoringService service;

    @BeforeEach
    void setUp() {
        service = new RecommendationScoringService(
                jobRecommendationService,
                recommendationDataRepository,
                skillCatalogRepository,
                embeddingRepository,
                aiRecommendationClient,
                new BigDecimal("0.40"),
                new BigDecimal("0.40"),
                new BigDecimal("0.20"));
    }

    @Test
    void returnsEmptyWithoutCallingAiWhenNoCandidates() {
        when(jobRecommendationService.findTopCandidates(7L)).thenReturn(List.of());

        assertThat(service.scoreTopCandidates(7L)).isEmpty();
        verifyNoInteractions(recommendationDataRepository, aiRecommendationClient);
    }

    @Test
    void returnsEmptyWhenProfileMissing() {
        when(jobRecommendationService.findTopCandidates(7L))
                .thenReturn(List.of(new JobCandidate(5L, 0.8)));
        when(recommendationDataRepository.findProfile(7L)).thenReturn(Optional.empty());

        assertThat(service.scoreTopCandidates(7L)).isEmpty();
        verifyNoInteractions(aiRecommendationClient);
    }

    @Test
    void buildsRequestWithResolvedSkillsAndReturnsScoredItems() {
        when(jobRecommendationService.findTopCandidates(7L))
                .thenReturn(List.of(new JobCandidate(5L, 0.8), new JobCandidate(6L, 0.5)));
        when(recommendationDataRepository.findProfile(7L))
                .thenReturn(Optional.of(new ProfileData("Hà Nội", 20_000_000L, "FULLTIME")));
        when(recommendationDataRepository.findJobs(List.of(5L, 6L)))
                .thenReturn(List.of(
                        new JobData(5L, new BigDecimal("2.0"), "MID", "Hà Nội",
                                new BigDecimal("30000000"), "FULLTIME"),
                        new JobData(6L, null, "INTERN", "Đà Nẵng", null, "PARTTIME")));
        when(recommendationDataRepository.findJobSkills(List.of(5L, 6L)))
                .thenReturn(List.of(
                        new JobSkillData(5L, 1L, "Java", 3),
                        new JobSkillData(6L, 2L, "Docker", null)));
        when(recommendationDataRepository.findSkills(7L))
                .thenReturn(List.of(new CandidateSkillData(null, "JS"), new CandidateSkillData(3L, "SQL")));
        when(recommendationDataRepository.findExperiences(7L))
                .thenReturn(List.of(new ExperienceData(LocalDate.of(2020, 1, 1), null)));
        when(skillCatalogRepository.findActiveSkills())
                .thenReturn(List.of(
                        new SkillCatalogEntry(1L, "Java", List.of("Java SE")),
                        new SkillCatalogEntry(3L, "SQL", List.of()),
                        new SkillCatalogEntry(9L, "JavaScript", List.of("JS"))));

        AiRecommendationResponse.Item item = new AiRecommendationResponse.Item(
                5L, new BigDecimal("92.4"), new BigDecimal("0.8"), new BigDecimal("0.75"),
                new BigDecimal("1.0"), new BigDecimal("1.0"), List.of("Java"), List.of("Docker"));
        when(aiRecommendationClient.recommend(any()))
                .thenReturn(new AiRecommendationResponse(
                        new BigDecimal("0.40"), new BigDecimal("0.40"), new BigDecimal("0.20"), List.of(item)));

        List<AiRecommendationResponse.Item> result = service.scoreTopCandidates(7L);

        assertThat(result).containsExactly(item);

        ArgumentCaptor<AiRecommendationRequest> captor = ArgumentCaptor.forClass(AiRecommendationRequest.class);
        verify(aiRecommendationClient).recommend(captor.capture());
        AiRecommendationRequest request = captor.getValue();

        assertThat(request.alpha()).isEqualByComparingTo("0.40");
        assertThat(request.beta()).isEqualByComparingTo("0.40");
        assertThat(request.gamma()).isEqualByComparingTo("0.20");
        assertThat(request.profile().profileId()).isEqualTo(7L);
        assertThat(request.profile().location()).isEqualTo("Hà Nội");
        assertThat(request.profile().desiredSalaryMin()).isEqualTo(20_000_000L);
        assertThat(request.profile().skills()).containsExactly(
                new AiRecommendationRequest.Skill(9L, "JavaScript"),
                new AiRecommendationRequest.Skill(3L, "SQL"));
        assertThat(request.profile().experiences()).containsExactly(
                new AiRecommendationRequest.Experience(LocalDate.of(2020, 1, 1), null));
        assertThat(request.jobs()).hasSize(2);
        assertThat(request.jobs().get(0).jobId()).isEqualTo(5L);
        assertThat(request.jobs().get(0).simSemantic()).isEqualTo(0.8);
        assertThat(request.jobs().get(0).skills()).containsExactly(
                new AiRecommendationRequest.JobSkill(1L, "Java", 3));
        assertThat(request.jobs().get(1).skills()).containsExactly(
                new AiRecommendationRequest.JobSkill(2L, "Docker", null));
    }

    @Test
    void skipsCandidatesWithoutJobData() {
        when(jobRecommendationService.findTopCandidates(7L))
                .thenReturn(List.of(new JobCandidate(5L, 0.8)));
        when(recommendationDataRepository.findProfile(7L))
                .thenReturn(Optional.of(new ProfileData("Hà Nội", null, "FULLTIME")));
        when(recommendationDataRepository.findJobs(List.of(5L))).thenReturn(List.of());

        assertThat(service.scoreTopCandidates(7L)).isEmpty();
        verify(recommendationDataRepository, never()).findSkills(any());
        verifyNoInteractions(aiRecommendationClient);
    }

    @Test
    void resolveSkillsDedupesAliasAndExplicitCategory() {
        when(skillCatalogRepository.findActiveSkills())
                .thenReturn(List.of(new SkillCatalogEntry(9L, "JavaScript", List.of("JS"))));

        List<AiRecommendationRequest.Skill> skills = service.resolveSkills(List.of(
                new CandidateSkillData(null, "js"),
                new CandidateSkillData(9L, "JavaScript"),
                new CandidateSkillData(null, "Giao tiếp")));

        assertThat(skills).containsExactly(
                new AiRecommendationRequest.Skill(9L, "JavaScript"),
                new AiRecommendationRequest.Skill(null, "Giao tiếp"));
    }

    @Test
    void normalizeRemovesVietnameseAccents() {
        assertThat(RecommendationScoringService.normalize("Kỹ năng Địa chỉ")).isEqualTo("ky nang dia chi");
    }

    @Test
    void scoreSingleJobScoresOneJobWithoutTop30Filter() {
        when(recommendationDataRepository.findProfile(7L))
                .thenReturn(Optional.of(new ProfileData("Hà Nội", 20_000_000L, "FULLTIME")));
        when(recommendationDataRepository.findJobs(List.of(100L)))
                .thenReturn(List.of(new JobData(100L, new BigDecimal("2.0"), "MID", "Hà Nội",
                        new BigDecimal("30000000"), "FULLTIME")));
        when(embeddingRepository.findCosineSimilarity(7L, 100L)).thenReturn(Optional.of(0.85));
        when(recommendationDataRepository.findJobSkills(List.of(100L)))
                .thenReturn(List.of(new JobSkillData(100L, 1L, "Java", 3)));
        when(recommendationDataRepository.findSkills(7L))
                .thenReturn(List.of(new CandidateSkillData(1L, "Java")));
        when(recommendationDataRepository.findExperiences(7L)).thenReturn(List.of());
        when(skillCatalogRepository.findActiveSkills()).thenReturn(List.of());

        AiRecommendationResponse.Item item = new AiRecommendationResponse.Item(
                100L, new BigDecimal("86.0"), new BigDecimal("0.85"), new BigDecimal("1.0"),
                new BigDecimal("1.0"), new BigDecimal("1.0"), List.of("Java"), List.of());
        when(aiRecommendationClient.recommend(any()))
                .thenReturn(new AiRecommendationResponse(
                        new BigDecimal("0.40"), new BigDecimal("0.40"), new BigDecimal("0.20"), List.of(item)));

        Optional<AiRecommendationResponse.Item> result = service.scoreSingleJob(7L, 100L);

        assertThat(result).isPresent();
        assertThat(result.get().score()).isEqualByComparingTo("86.0");
    }
}
