package vn.tuyendung.backend.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.job.dto.PublicJobDetailResponse;
import vn.tuyendung.backend.job.dto.PublicJobPageResponse;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.job.repository.PublicJobRepository;
import vn.tuyendung.backend.job.repository.PublicJobRepository.PublicJobDetailRow;
import vn.tuyendung.backend.job.repository.PublicJobRepository.PublicJobRow;
import vn.tuyendung.backend.job.repository.PublicJobRepository.SearchFilter;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationDataRepository.JobSkillData;

@ExtendWith(MockitoExtension.class)
class PublicJobServiceTest {

    @Mock
    private PublicJobRepository publicJobRepository;

    @Mock
    private RecommendationDataRepository recommendationDataRepository;

    @Mock
    private RecommendationCacheRepository recommendationCacheRepository;

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    private PublicJobService service;

    @BeforeEach
    void setUp() {
        service = new PublicJobService(
                publicJobRepository,
                recommendationDataRepository,
                recommendationCacheRepository,
                hoSoUngVienRepository);
    }

    @Test
    void searchUsesDefaultPagingAndMapsSkills() {
        when(publicJobRepository.count(any())).thenReturn(21L);
        when(publicJobRepository.findPage(any(), eq(0L), eq(20))).thenReturn(List.of(row(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of(
                new JobSkillData(7L, 1L, "Java", 1),
                new JobSkillData(7L, 2L, "Spring Boot", 3)));

        PublicJobPageResponse response = service.search(null, null, null, null, null, 0, 20);

        assertThat(response.totalItems()).isEqualTo(21L);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.items()).hasSize(1);
        // Kỹ năng nặng hơn (weight lớn) đứng trước
        assertThat(response.items().get(0).skills()).containsExactly("Spring Boot", "Java");
        assertThat(response.items().get(0).companyName()).isEqualTo("ACME");
        assertThat(response.items().get(0).industryName()).isEqualTo("Công nghệ thông tin");
    }

    @Test
    void searchClampsPageAndSize() {
        when(publicJobRepository.count(any())).thenReturn(0L);
        when(publicJobRepository.findPage(any(), eq(0L), eq(100))).thenReturn(List.of());

        PublicJobPageResponse response = service.search(null, null, null, null, null, -3, 500);

        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(100);
        assertThat(response.totalPages()).isZero();
        verify(recommendationDataRepository, never()).findJobSkills(any());
    }

    @Test
    void searchNormalisesFilterParameters() {
        when(publicJobRepository.count(any())).thenReturn(0L);
        when(publicJobRepository.findPage(any(), eq(20L), eq(10))).thenReturn(List.of());

        service.search("  java ", 4L, "  Ha Noi ", "10000000", "full_time", 2, 10);

        ArgumentCaptor<SearchFilter> captor = ArgumentCaptor.forClass(SearchFilter.class);
        verify(publicJobRepository).count(captor.capture());
        SearchFilter filter = captor.getValue();
        assertThat(filter.keyword()).isEqualTo("java");
        assertThat(filter.industryId()).isEqualTo(4L);
        assertThat(filter.location()).isEqualTo("Ha Noi");
        assertThat(filter.salaryMin()).isEqualByComparingTo("10000000");
        assertThat(filter.workType()).isEqualTo(HinhThucLamViec.FULLTIME);
    }

    @Test
    void searchRejectsInvalidSalary() {
        assertThatThrownBy(() -> service.search(null, null, null, "mười triệu", null, 0, 20))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("TIN_INVALID_SALARY"));
        verify(publicJobRepository, never()).count(any());
    }

    @Test
    void searchRejectsNegativeSalary() {
        assertThatThrownBy(() -> service.search(null, null, null, "-1", null, 0, 20))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("TIN_INVALID_SALARY"));
    }

    @Test
    void searchRejectsInvalidWorkType() {
        assertThatThrownBy(() -> service.search(null, null, null, null, "hai-mua", 0, 20))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> assertThat(((AuthException) exception).getCode())
                        .isEqualTo("TIN_INVALID_WORK_TYPE"));
    }

    @Test
    void detailReturns404WhenJobNotPublic() {
        when(publicJobRepository.findPublicJob(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(9L, null))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_FOUND");
                    assertThat(authException.getStatus().value()).isEqualTo(404);
                });
    }

    @Test
    void detailForGuestHasNoMatchInfo() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of(
                new JobSkillData(7L, 1L, "Java", 3)));

        PublicJobDetailResponse response = service.get(7L, null);

        assertThat(response.jobId()).isEqualTo(7L);
        assertThat(response.match()).isNull();
        assertThat(response.skills()).hasSize(1);
        assertThat(response.skills().get(0).name()).isEqualTo("Java");
        assertThat(response.company().name()).isEqualTo("ACME");
        assertThat(response.industryName()).isEqualTo("Công nghệ thông tin");
        verify(publicJobRepository).incrementViewCount(7L);
        verify(hoSoUngVienRepository, never()).findByTaiKhoanAccountId(any());
    }

    @Test
    void detailForConfirmedCandidateIncludesCachedMatch() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of());
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(2L, TrangThaiHoSo.CONFIRMED)));
        when(recommendationCacheRepository.findLatestFor(2L, 7L)).thenReturn(Optional.of(
                new CachedRecommendation(7L, new BigDecimal("82.50"),
                        List.of("Java"), List.of("Docker"))));

        PublicJobDetailResponse response = service.get(7L, 1L);

        assertThat(response.match()).isNotNull();
        assertThat(response.match().score()).isEqualByComparingTo("82.5");
        assertThat(response.match().matchedSkills()).containsExactly("Java");
        assertThat(response.match().missingSkills()).containsExactly("Docker");
    }

    @Test
    void detailForUnconfirmedProfileHasNoMatch() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of());
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L))
                .thenReturn(Optional.of(profile(2L, TrangThaiHoSo.PENDING_CONFIRM)));

        assertThat(service.get(7L, 1L).match()).isNull();
        verify(recommendationCacheRepository, never()).findLatestFor(any(), any());
    }

    @Test
    void detailIncludesSimilarJobsOfSameIndustryWhenVectorMatchesEmpty() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of());
        when(publicJobRepository.findSimilarJobsByVector(7L, 5)).thenReturn(List.of());
        when(publicJobRepository.findSimilarJobs(7L, 4L, 5)).thenReturn(List.of(row(8L)));
        when(recommendationDataRepository.findJobSkills(List.of(8L))).thenReturn(List.of(
                new JobSkillData(8L, 1L, "Java", 2)));

        PublicJobDetailResponse response = service.get(7L, null);

        assertThat(response.similarJobs()).hasSize(1);
        assertThat(response.similarJobs().get(0).jobId()).isEqualTo(8L);
        assertThat(response.similarJobs().get(0).skills()).containsExactly("Java");
    }

    @Test
    void getSimilarJobsUsesVectorFirstWithoutIndustryFallback() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(publicJobRepository.findSimilarJobsByVector(7L, 5)).thenReturn(List.of(row(12L)));
        when(recommendationDataRepository.findJobSkills(List.of(12L))).thenReturn(List.of(
                new JobSkillData(12L, 1L, "Spring Boot", 3)));

        var similar = service.getSimilarJobs(7L, 5);

        assertThat(similar).hasSize(1);
        assertThat(similar.get(0).jobId()).isEqualTo(12L);
        assertThat(similar.get(0).skills()).containsExactly("Spring Boot");
        verify(publicJobRepository, never()).findSimilarJobs(any(), any(), eq(5));
    }

    @Test
    void detailForAccountWithoutProfileHasNoMatch() {
        when(publicJobRepository.findPublicJob(7L)).thenReturn(Optional.of(detailRow(7L)));
        when(recommendationDataRepository.findJobSkills(List.of(7L))).thenReturn(List.of());
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThat(service.get(7L, 1L).match()).isNull();
        verify(recommendationCacheRepository, never()).findLatestFor(any(), any());
    }

    private static PublicJobRow row(Long jobId) {
        return new PublicJobRow(
                jobId,
                "Backend Developer",
                "ACME",
                "https://cdn/acme.png",
                "Ha Noi",
                "FULLTIME",
                new BigDecimal("15000000"),
                new BigDecimal("25000000"),
                LocalDate.parse("2026-12-31"),
                4L,
                "Công nghệ thông tin",
                OffsetDateTime.parse("2026-12-01T09:00:00+07:00"));
    }

    private static PublicJobDetailRow detailRow(Long jobId) {
        return new PublicJobDetailRow(
                jobId,
                "Backend Developer",
                "Mô tả công việc",
                "Java, Spring Boot",
                new BigDecimal("1"),
                "JUNIOR",
                "Ha Noi",
                new BigDecimal("15000000"),
                new BigDecimal("25000000"),
                "FULLTIME",
                LocalDate.parse("2026-12-31"),
                4L,
                "Công nghệ thông tin",
                3L,
                "ACME",
                "https://acme.vn",
                "1 Đại Cồ Việt",
                "Công ty phần mềm",
                "https://cdn/acme.png",
                "50-100",
                OffsetDateTime.parse("2026-12-01T09:00:00+07:00"),
                OffsetDateTime.parse("2026-11-30T08:00:00+07:00"));
    }

    private static HoSoUngVien profile(Long profileId, TrangThaiHoSo status) {
        HoSoUngVien profile = new HoSoUngVien();
        profile.setProfileId(profileId);
        profile.setProfileStatus(status);
        return profile;
    }
}
