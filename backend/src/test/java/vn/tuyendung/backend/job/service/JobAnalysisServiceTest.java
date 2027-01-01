package vn.tuyendung.backend.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.job.dto.AiJobAnalysisRequest;
import vn.tuyendung.backend.job.dto.AiJobAnalysisResponse;
import vn.tuyendung.backend.common.dto.SkillCatalogEntry;
import vn.tuyendung.backend.job.entity.CapBacTin;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.job.entity.TinKyNang;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.common.repository.SkillCatalogRepository;
import vn.tuyendung.backend.job.repository.TinKyNangRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.RecommendationCacheService;

@ExtendWith(MockitoExtension.class)
class JobAnalysisServiceTest {

    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;

    @Mock
    private TinKyNangRepository tinKyNangRepository;

    @Mock
    private SkillCatalogRepository skillCatalogRepository;

    @Mock
    private EmbeddingRepository embeddingRepository;

    @Mock
    private AiJobAnalysisClient aiJobAnalysisClient;

    @Mock
    private RecommendationCacheService recommendationCacheService;

    private JobAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new JobAnalysisService(
                tinTuyenDungRepository,
                tinKyNangRepository,
                skillCatalogRepository,
                embeddingRepository,
                aiJobAnalysisClient,
                recommendationCacheService
        );
    }

    @Test
    void analyzeStoresJobVectorAndAddsMissingCatalogSkills() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.APPROVED);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of(new TinKyNang(100L, 10L, 2)));
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog());
        when(skillCatalogRepository.findNameById(1L)).thenReturn("Công nghệ thông tin");
        when(aiJobAnalysisClient.analyze(any(AiJobAnalysisRequest.class))).thenReturn(response(
                List.of("Java", "Spring Boot", "NodeJS")));

        service.analyze(100L);

        verify(embeddingRepository).upsertJobVector(
                eq(100L), eq("paraphrase-multilingual-MiniLM-L12-v2"), anyList());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TinKyNang>> captor = ArgumentCaptor.forClass(List.class);
        verify(tinKyNangRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        TinKyNang added = captor.getValue().get(0);
        assertThat(added.getJobId()).isEqualTo(100L);
        assertThat(added.getCategoryId()).isEqualTo(11L);
        assertThat(added.getWeight()).isEqualTo(1);

        // FR-24: tin mới duyệt phải khiến cache gợi ý của ứng viên hết hạn.
        verify(recommendationCacheService).expireAll();
    }

    @Test
    void analyzeBuildsRequestWithSelectedSkillsAndIndustryName() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.APPROVED);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of(new TinKyNang(100L, 10L, 2)));
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog());
        when(skillCatalogRepository.findNameById(1L)).thenReturn("Công nghệ thông tin");
        when(aiJobAnalysisClient.analyze(any(AiJobAnalysisRequest.class))).thenReturn(response(List.of("Java")));

        service.analyze(100L);

        ArgumentCaptor<AiJobAnalysisRequest> captor = ArgumentCaptor.forClass(AiJobAnalysisRequest.class);
        verify(aiJobAnalysisClient).analyze(captor.capture());
        AiJobAnalysisRequest request = captor.getValue();
        assertThat(request.jobId()).isEqualTo(100L);
        assertThat(request.title()).isEqualTo("Lập trình viên Java");
        assertThat(request.requiredSkills()).isEqualTo("Java, Spring Boot");
        assertThat(request.skills()).containsExactly("Java");
        assertThat(request.industry()).isEqualTo("Công nghệ thông tin");
        assertThat(request.skillCatalog()).hasSize(3);
        verify(tinKyNangRepository, org.mockito.Mockito.never()).saveAll(anyList());
    }

    @Test
    void analyzeCoalescesNullRequiredSkillsToEmptyString() {
        TinTuyenDung tin = tin(101L, TrangThaiTin.APPROVED);
        tin.setRequiredSkills(null);
        when(tinTuyenDungRepository.findById(101L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(101L)).thenReturn(List.of());
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog());
        when(skillCatalogRepository.findNameById(1L)).thenReturn("Công nghệ thông tin");
        when(aiJobAnalysisClient.analyze(any(AiJobAnalysisRequest.class))).thenReturn(response(List.of("Java")));

        service.analyze(101L);

        ArgumentCaptor<AiJobAnalysisRequest> captor = ArgumentCaptor.forClass(AiJobAnalysisRequest.class);
        verify(aiJobAnalysisClient).analyze(captor.capture());
        assertThat(captor.getValue().requiredSkills()).isEqualTo("");
    }

    @Test
    void analyzeSkipsWhenJobMissing() {
        when(tinTuyenDungRepository.findById(999L)).thenReturn(Optional.empty());

        service.analyze(999L);

        verifyNoInteractions(aiJobAnalysisClient, embeddingRepository, skillCatalogRepository);
    }

    @Test
    void analyzeSkipsWhenJobNotApproved() {
        when(tinTuyenDungRepository.findById(100L))
                .thenReturn(Optional.of(tin(100L, TrangThaiTin.PENDING)));

        service.analyze(100L);

        verifyNoInteractions(aiJobAnalysisClient, embeddingRepository, skillCatalogRepository);
    }

    @Test
    void analyzeSwallowsAiFailureAndDoesNotStoreVector() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.APPROVED);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of());
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog());
        when(skillCatalogRepository.findNameById(1L)).thenReturn("Công nghệ thông tin");
        when(aiJobAnalysisClient.analyze(any(AiJobAnalysisRequest.class)))
                .thenThrow(new AiJobAnalysisException("AI chưa sẵn sàng"));

        service.analyze(100L);

        verifyNoInteractions(embeddingRepository);
        verifyNoInteractions(recommendationCacheService);
    }

    @Test
    void analyzeBackfillsMinExperienceAndJobLevelWhenBlankOnJob() {
        TinTuyenDung tin = tin(100L, TrangThaiTin.APPROVED);
        tin.setMinExperience(null);
        tin.setJobLevel(null);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin));
        when(tinKyNangRepository.findByJobId(100L)).thenReturn(List.of());
        when(skillCatalogRepository.findActiveSkills()).thenReturn(catalog());
        when(skillCatalogRepository.findNameById(1L)).thenReturn("Công nghệ thông tin");
        when(aiJobAnalysisClient.analyze(any(AiJobAnalysisRequest.class))).thenReturn(
                new AiJobAnalysisResponse(
                        List.of("Java"),
                        new BigDecimal("3.0"),
                        "SENIOR",
                        Collections.nCopies(384, 0.5),
                        "paraphrase-multilingual-MiniLM-L12-v2",
                        384));

        service.analyze(100L);

        assertThat(tin.getMinExperience()).isEqualByComparingTo("3.0");
        assertThat(tin.getJobLevel()).isEqualTo(CapBacTin.SENIOR);
        verify(tinTuyenDungRepository).save(tin);
    }

    @Test
    void chuanHoaRemovesAccentsAndNormalisesSpaces() {
        assertThat(JobAnalysisService.chuanHoa("  Kỹ   Năng Địa Chỉ ")).isEqualTo("ky nang dia chi");
    }

    private static List<SkillCatalogEntry> catalog() {
        return List.of(
                new SkillCatalogEntry(10L, "Java", List.of("Java SE")),
                new SkillCatalogEntry(11L, "Spring Boot", List.of("SpringBoot")),
                new SkillCatalogEntry(12L, "PostgreSQL", List.of("Postgres"))
        );
    }

    private static AiJobAnalysisResponse response(List<String> skills) {
        return new AiJobAnalysisResponse(
                skills,
                new BigDecimal("2.0"),
                "MID",
                Collections.nCopies(384, 0.5),
                "paraphrase-multilingual-MiniLM-L12-v2",
                384
        );
    }

    private static TinTuyenDung tin(Long jobId, TrangThaiTin status) {
        TinTuyenDung tin = new TinTuyenDung();
        tin.setJobId(jobId);
        tin.setCompanyId(5L);
        tin.setTitle("Lập trình viên Java");
        tin.setDescription("Mô tả công việc");
        tin.setRequiredSkills("Java, Spring Boot");
        tin.setMinExperience(new BigDecimal("2.0"));
        tin.setJobLevel(CapBacTin.MID);
        tin.setLocation("Hà Nội");
        tin.setWorkType(HinhThucLamViec.FULLTIME);
        tin.setIndustryId(1L);
        tin.setStatus(status);
        tin.setViewCount(0);
        tin.setCreatedAt(OffsetDateTime.parse("2026-12-04T00:00:00Z"));
        tin.setUpdatedAt(OffsetDateTime.parse("2026-12-05T00:00:00Z"));
        return tin;
    }
}
