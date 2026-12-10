package vn.tuyendung.backend.candidate.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import vn.tuyendung.backend.recommendation.dto.AiRecommendationResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenListItemResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRequest;
import vn.tuyendung.backend.candidate.dto.UngTuyenResponse;
import vn.tuyendung.backend.candidate.dto.UngTuyenRutResponse;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.ApplicationListItem;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository;
import vn.tuyendung.backend.recommendation.repository.RecommendationCacheRepository.CachedRecommendation;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.service.RecommendationScoringService;
import vn.tuyendung.backend.notification.service.ThongBaoService;

@ExtendWith(MockitoExtension.class)
class UngTuyenServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;
    @Mock
    private CvRepository cvRepository;
    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;
    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;
    @Mock
    private RecommendationCacheRepository recommendationCacheRepository;
    @Mock
    private RecommendationScoringService recommendationScoringService;
    @Mock
    private PhanHoiRepository phanHoiRepository;
    @Mock
    private ThongBaoService thongBaoService;

    private UngTuyenService service;

    @BeforeEach
    void setUp() {
        service = new UngTuyenService(
                hoSoUngVienRepository, cvRepository, tinTuyenDungRepository,
                hoSoUngTuyenRepository, recommendationCacheRepository,
                recommendationScoringService, phanHoiRepository, thongBaoService);
    }

    @Test
    void appliesWithSnapshotOfScoreAndSkills() {
        givenProfileAndCv();
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(recommendationCacheRepository.findLatestFor(2L, 100L)).thenReturn(Optional.of(
                new CachedRecommendation(100L, new BigDecimal("88.50"),
                        List.of("Java", "Spring"), List.of("Docker"))));
        when(hoSoUngTuyenRepository.insertApplication(
                eq(100L), eq(2L), eq(7L), eq("Em rất quan tâm vị trí này."),
                eq(new BigDecimal("88.50")), eq(List.of("Java", "Spring")), eq(List.of("Docker")),
                any(OffsetDateTime.class)))
                .thenReturn(55L);

        UngTuyenResponse response = service.apply(
                account(1L),
                new UngTuyenRequest(100L, 7L, "  Em rất quan tâm vị trí này.  "));

        assertThat(response.applicationId()).isEqualTo(55L);
        assertThat(response.jobId()).isEqualTo(100L);
        assertThat(response.cvId()).isEqualTo(7L);
        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.SUBMITTED);
        assertThat(response.coverLetter()).isEqualTo("Em rất quan tâm vị trí này.");
        assertThat(response.matchScore()).isEqualByComparingTo("88.50");
        assertThat(response.matchedSkills()).containsExactly("Java", "Spring");
        assertThat(response.missingSkills()).containsExactly("Docker");
        assertThat(response.appliedAt()).isNotNull();
        verify(phanHoiRepository).insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.APPLY), any(OffsetDateTime.class));
        verifyNoInteractions(recommendationScoringService);
    }

    @Test
    void appliesWithFallbackOnDemandScoringWhenUncached() {
        givenProfileAndCv();
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(recommendationCacheRepository.findLatestFor(2L, 100L)).thenReturn(Optional.empty());
        when(recommendationScoringService.scoreSingleJob(2L, 100L)).thenReturn(Optional.of(
                new AiRecommendationResponse.Item(
                        100L, new BigDecimal("77.25"), BigDecimal.ZERO, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, List.of("Java"), List.of("Kubernetes"))));
        when(hoSoUngTuyenRepository.insertApplication(
                eq(100L), eq(2L), eq(7L), isNull(), eq(new BigDecimal("77.25")),
                eq(List.of("Java")), eq(List.of("Kubernetes")), any(OffsetDateTime.class)))
                .thenReturn(57L);

        UngTuyenResponse response = service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null));

        assertThat(response.applicationId()).isEqualTo(57L);
        assertThat(response.matchScore()).isEqualByComparingTo("77.25");
        assertThat(response.matchedSkills()).containsExactly("Java");
        assertThat(response.missingSkills()).containsExactly("Kubernetes");
        verify(phanHoiRepository).insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.APPLY), any(OffsetDateTime.class));
    }

    @Test
    void appliesWithoutSnapshotWhenJobNeverScored() {
        givenProfileAndCv();
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(recommendationCacheRepository.findLatestFor(2L, 100L)).thenReturn(Optional.empty());
        when(recommendationScoringService.scoreSingleJob(2L, 100L)).thenReturn(Optional.empty());
        when(hoSoUngTuyenRepository.insertApplication(
                eq(100L), eq(2L), eq(7L), isNull(), isNull(), eq(List.of()), eq(List.of()),
                any(OffsetDateTime.class)))
                .thenReturn(56L);

        UngTuyenResponse response = service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, "   "));

        assertThat(response.applicationId()).isEqualTo(56L);
        assertThat(response.coverLetter()).isNull();
        assertThat(response.matchScore()).isNull();
        assertThat(response.matchedSkills()).isEmpty();
        assertThat(response.missingSkills()).isEmpty();
    }

    @Test
    void rejectsUnknownJob() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(999L, 7L, null)))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("Không tìm thấy tin tuyển dụng.");

        verifyNoInteractions(cvRepository, hoSoUngTuyenRepository, recommendationCacheRepository);
    }

    @Test
    void rejectsCvOfAnotherProfile() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(7L, 2L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("Không tìm thấy CV.");

        verify(hoSoUngTuyenRepository, never()).insertApplication(
                any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectsExpiredJob() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        TinTuyenDung expired = tin(100L);
        expired.setDeadline(LocalDate.now().minusDays(1));
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOfSatisfying(AuthException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("TIN_NOT_OPEN");
                    assertThat(exception.getMessage()).contains("Tin đã đóng");
                });

        verifyNoInteractions(cvRepository, hoSoUngTuyenRepository, recommendationCacheRepository);
    }

    @Test
    void rejectsJobNotApproved() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        TinTuyenDung pending = tin(100L);
        pending.setStatus(TrangThaiTin.PENDING);
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOfSatisfying(AuthException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("TIN_NOT_OPEN"));

        verifyNoInteractions(hoSoUngTuyenRepository);
    }

    @Test
    void rejectsDuplicateApplication() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(hoSoUngTuyenRepository.existsActiveApplication(100L, 2L)).thenReturn(true);

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOfSatisfying(AuthException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("UNG_TUYEN_ALREADY_APPLIED");
                    assertThat(exception.getMessage()).isEqualTo("Bạn đã ứng tuyển tin này.");
                });

        verify(hoSoUngTuyenRepository, never()).insertApplication(
                any(), any(), any(), any(), any(), any(), any(), any());
        verifyNoInteractions(cvRepository, recommendationCacheRepository);
    }

    @Test
    void mapsUniqueIndexViolationToConflict() {
        givenProfileAndCv();
        when(tinTuyenDungRepository.findById(100L)).thenReturn(Optional.of(tin(100L)));
        when(recommendationCacheRepository.findLatestFor(2L, 100L)).thenReturn(Optional.empty());
        when(hoSoUngTuyenRepository.insertApplication(
                any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("uq_ho_so_ung_tuyen_active"));

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOfSatisfying(AuthException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("UNG_TUYEN_ALREADY_APPLIED"));
    }

    @Test
    void rejectsCandidateWithoutProfile() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.apply(
                account(1L), new UngTuyenRequest(100L, 7L, null)))
                .isInstanceOf(HoSoNotFoundException.class);

        verifyNoInteractions(cvRepository, hoSoUngTuyenRepository, recommendationCacheRepository);
    }

    @Test
    void listsApplicationsWithWithdrawFlag() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(hoSoUngTuyenRepository.findByProfileId(2L)).thenReturn(List.of(
                application(55L, 100L, TrangThaiUngTuyen.SUBMITTED),
                application(54L, 99L, TrangThaiUngTuyen.REJECTED),
                application(53L, 98L, TrangThaiUngTuyen.INTERVIEW)));

        List<UngTuyenListItemResponse> items = service.list(account(1L));

        assertThat(items).extracting(UngTuyenListItemResponse::applicationId)
                .containsExactly(55L, 54L, 53L);
        assertThat(items).extracting(UngTuyenListItemResponse::canWithdraw)
                .containsExactly(true, false, true);
        assertThat(items.get(0).jobTitle()).isEqualTo("Backend Developer");
        assertThat(items.get(0).company()).isEqualTo("ACME");
        assertThat(items.get(0).location()).isEqualTo("Hà Nội");
        assertThat(items.get(0).matchScore()).isEqualByComparingTo("88.50");
    }

    @Test
    void withdrawsActiveApplication() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(hoSoUngTuyenRepository.findStatus(55L, 2L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.VIEWED));
        when(hoSoUngTuyenRepository.withdraw(eq(55L), eq(2L), any(OffsetDateTime.class)))
                .thenReturn(1);

        UngTuyenRutResponse response = service.withdraw(account(1L), 55L);

        assertThat(response.applicationId()).isEqualTo(55L);
        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.WITHDRAWN);
        assertThat(response.updatedAt()).isNotNull();
        verify(thongBaoService).thongBaoUngVienRutHoSo(55L);
    }

    @Test
    void rejectsWithdrawOfUnknownApplication() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(hoSoUngTuyenRepository.findStatus(55L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.withdraw(account(1L), 55L))
                .isInstanceOfSatisfying(AuthException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("UNG_TUYEN_NOT_FOUND");
                    assertThat(exception.getStatus()).isEqualTo(org.springframework.http.HttpStatus.NOT_FOUND);
                });

        verify(hoSoUngTuyenRepository, never()).withdraw(any(), any(), any());
    }

    @Test
    void rejectsWithdrawOfFinishedApplication() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(hoSoUngTuyenRepository.findStatus(55L, 2L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.HIRED));

        assertThatThrownBy(() -> service.withdraw(account(1L), 55L))
                .isInstanceOfSatisfying(AuthException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("UNG_TUYEN_NOT_WITHDRAWABLE"));

        verify(hoSoUngTuyenRepository, never()).withdraw(any(), any(), any());
    }

    @Test
    void rejectsWithdrawWhenStatusChangedConcurrently() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(hoSoUngTuyenRepository.findStatus(55L, 2L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.SUBMITTED));
        when(hoSoUngTuyenRepository.withdraw(eq(55L), eq(2L), any(OffsetDateTime.class)))
                .thenReturn(0);

        assertThatThrownBy(() -> service.withdraw(account(1L), 55L))
                .isInstanceOfSatisfying(AuthException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("UNG_TUYEN_NOT_WITHDRAWABLE"));
    }

    private static ApplicationListItem application(Long applicationId, Long jobId, TrangThaiUngTuyen status) {
        return new ApplicationListItem(
                applicationId,
                jobId,
                "Backend Developer",
                "ACME",
                "Hà Nội",
                status,
                OffsetDateTime.parse("2026-12-07T10:15:30+07:00"),
                new BigDecimal("88.50"));
    }

    private void givenProfileAndCv() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        Cv cv = new Cv();
        cv.setCvId(7L);
        cv.setHoSo(profile());
        when(cvRepository.findByCvIdAndHoSoProfileIdAndDeletedAtIsNull(7L, 2L))
                .thenReturn(Optional.of(cv));
    }

    private static TaiKhoan account(Long accountId) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(accountId);
        return account;
    }

    private static HoSoUngVien profile() {
        HoSoUngVien profile = new HoSoUngVien();
        profile.setProfileId(2L);
        return profile;
    }

    private static TinTuyenDung tin(Long jobId) {
        TinTuyenDung tin = new TinTuyenDung();
        tin.setJobId(jobId);
        tin.setStatus(TrangThaiTin.APPROVED);
        tin.setDeadline(LocalDate.now().plusDays(10));
        return tin;
    }
}
