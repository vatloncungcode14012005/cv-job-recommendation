package vn.tuyendung.backend.employer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenRequest;
import vn.tuyendung.backend.employer.dto.CapNhatTrangThaiUngTuyenResponse;
import vn.tuyendung.backend.employer.dto.UngVienHoSoChiTietResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenListItemResponse;
import vn.tuyendung.backend.employer.dto.UngVienUngTuyenPageResponse;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.HocVan;
import vn.tuyendung.backend.candidate.entity.KinhNghiem;
import vn.tuyendung.backend.candidate.entity.KyNangUngVien;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.job.entity.TinTuyenDung;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.EmployerApplicationDetailRow;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.EmployerApplicationRow;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository.StatusUpdateRow;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.candidate.service.CvStorageService;
import vn.tuyendung.backend.notification.service.ThongBaoService;

@ExtendWith(MockitoExtension.class)
class UngTuyenNhaTuyenDungServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;
    @Mock
    private CongTyRepository congTyRepository;
    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;
    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;
    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;
    @Mock
    private KinhNghiemRepository kinhNghiemRepository;
    @Mock
    private HocVanRepository hocVanRepository;
    @Mock
    private CvStorageService cvStorageService;
    @Mock
    private ThongBaoService thongBaoService;

    private UngTuyenNhaTuyenDungService service;

    @BeforeEach
    void setUp() {
        service = new UngTuyenNhaTuyenDungService(
                taiKhoanRepository, congTyRepository, tinTuyenDungRepository, hoSoUngTuyenRepository,
                kyNangUngVienRepository, kinhNghiemRepository, hocVanRepository, cvStorageService,
                thongBaoService);
    }

    @Test
    void returnsApplicationsInRepositoryOrderWithSnapshotScore() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(2L);
        when(hoSoUngTuyenRepository.findForEmployer(100L, 20, 0L)).thenReturn(List.of(
                row(11L, 7L, "Nguyễn Văn A", "Backend Developer", new BigDecimal("92.50")),
                row(12L, 8L, "Trần Thị B", "Java Developer", null)));

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, 0, 20);

        assertThat(response.items()).hasSize(2);
        assertThat(response.items().get(0).matchScore()).isEqualByComparingTo("92.50");
        assertThat(response.items().get(0).fullName()).isEqualTo("Nguyễn Văn A");
        assertThat(response.items().get(0).status()).isEqualTo(TrangThaiUngTuyen.SUBMITTED);
        assertThat(response.items().get(1).matchScore()).isNull();
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalItems()).isEqualTo(2L);
        assertThat(response.totalPages()).isEqualTo(1);
    }

    @Test
    void computesTotalPagesByRoundingUp() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(21L);
        when(hoSoUngTuyenRepository.findForEmployer(100L, 20, 20L)).thenReturn(List.of());

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, 1, 20);

        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.page()).isEqualTo(1);
    }

    @Test
    void skipsPageQueryWhenJobHasNoApplication() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(0L);

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, 0, 20);

        assertThat(response.items()).isEmpty();
        assertThat(response.totalItems()).isZero();
        assertThat(response.totalPages()).isZero();
        verify(hoSoUngTuyenRepository, never()).findForEmployer(anyLong(), anyInt(), anyLong());
    }

    @Test
    void clampsNegativePageToZero() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(1L);
        when(hoSoUngTuyenRepository.findForEmployer(100L, 20, 0L))
                .thenReturn(List.of(row(11L, 7L, "Nguyễn Văn A", null, new BigDecimal("50.00"))));

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, -3, 20);

        assertThat(response.page()).isZero();
    }

    @Test
    void usesDefaultPageSizeWhenSizeIsNotPositive() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(0L);

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, 0, 0);

        assertThat(response.size()).isEqualTo(20);
    }

    @Test
    void capsPageSizeAt100() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.countForEmployer(100L)).thenReturn(0L);

        UngVienUngTuyenPageResponse response = service.list(1L, 100L, 0, 999);

        assertThat(response.size()).isEqualTo(100);
    }

    @Test
    void rejectsJobOfAnotherEmployer() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company()));
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(1L, 100L, 0, 20))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("TIN_NOT_FOUND");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                });
        verifyNoInteractions(hoSoUngTuyenRepository);
    }

    @Test
    void requiresCompanyProfile() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(1L, 100L, 0, 20))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_COMPANY_REQUIRED");
        verifyNoInteractions(tinTuyenDungRepository, hoSoUngTuyenRepository);
    }

    @Test
    void requiresEmployerRole() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.CANDIDATE)));

        assertThatThrownBy(() -> service.list(1L, 100L, 0, 20))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(congTyRepository, hoSoUngTuyenRepository);
    }

    @Test
    void failsWhenAccountDoesNotExist() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(1L, 100L, 0, 20))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("AUTH_ACCOUNT_NOT_FOUND");
    }

    @Test
    void detailReturnsCandidateProfileAndCvThenMarksViewed() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.SUBMITTED)));
        when(hoSoUngTuyenRepository.markViewed(eq(11L), any())).thenReturn(1);
        givenProfileLists();

        UngVienHoSoChiTietResponse response = service.detail(1L, 100L, 11L);

        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.VIEWED);
        assertThat(response.candidate().fullName()).isEqualTo("Nguyễn Văn A");
        assertThat(response.candidate().email()).isEqualTo("candidate@example.com");
        assertThat(response.candidate().desiredSalaryMin()).isEqualTo(15_000_000L);
        assertThat(response.cv().cvId()).isEqualTo(30L);
        assertThat(response.cv().fileName()).isEqualTo("cv-nguyen-van-a.docx");
        assertThat(response.cv().fileAvailable()).isTrue();
        assertThat(response.matchScore()).isEqualByComparingTo("92.50");
        assertThat(response.matchedSkills()).containsExactly("Java", "Spring Boot");
        assertThat(response.skills()).hasSize(1);
        assertThat(response.skills().get(0).name()).isEqualTo("Java");
        assertThat(response.skills().get(0).level()).isEqualTo(3);
        assertThat(response.experiences()).hasSize(1);
        assertThat(response.educations()).hasSize(1);
        verify(hoSoUngTuyenRepository).markViewed(eq(11L), any());
    }

    @Test
    void detailDoesNotMarkViewedAgain() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.VIEWED)));
        givenProfileLists();

        UngVienHoSoChiTietResponse response = service.detail(1L, 100L, 11L);

        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.VIEWED);
        verify(hoSoUngTuyenRepository, never()).markViewed(anyLong(), any());
    }

    @Test
    void detailKeepsStatusWhenViewedUpdateLosesRace() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.SUBMITTED)));
        // Request khác đã xem trước đó nên câu UPDATE có điều kiện không cập nhật dòng nào.
        when(hoSoUngTuyenRepository.markViewed(eq(11L), any())).thenReturn(0);
        givenProfileLists();

        UngVienHoSoChiTietResponse response = service.detail(1L, 100L, 11L);

        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.SUBMITTED);
    }

    @Test
    void detailReturns404ForUnknownApplication() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.detail(1L, 100L, 11L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_NOT_FOUND");
    }

    @Test
    void detailReturns404ForWithdrawnApplication() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.WITHDRAWN)));

        assertThatThrownBy(() -> service.detail(1L, 100L, 11L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_NOT_FOUND");
        verifyNoInteractions(kyNangUngVienRepository);
    }

    @Test
    void detailRejectsJobOfAnotherEmployer() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company()));
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.detail(1L, 100L, 11L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_FOUND");
        verifyNoInteractions(hoSoUngTuyenRepository);
    }

    @Test
    void cvFileReturnsBytesWithContentTypeByExtension() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.VIEWED)));
        byte[] content = {0x50, 0x4B, 0x03, 0x04};
        when(cvStorageService.doc("7/cv-file.docx")).thenReturn(content);

        UngTuyenNhaTuyenDungService.CvFile file = service.cvFile(1L, 100L, 11L);

        assertThat(file.data()).isEqualTo(content);
        assertThat(file.fileName()).isEqualTo("cv-nguyen-van-a.docx");
        assertThat(file.contentType())
                .isEqualTo("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    @Test
    void cvFileReturns404WhenApplicationHasNoCv() {
        givenEmployerAndOwnJob();
        EmployerApplicationDetailRow row = new EmployerApplicationDetailRow(
                11L, 100L, 7L, null, null, TrangThaiUngTuyen.VIEWED,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"), null, List.of(), List.of(),
                "Nguyễn Văn A", null, null, null, null, null, null, "candidate@example.com",
                null, null, null, null, null, null, null, null);
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L)).thenReturn(Optional.of(row));

        assertThatThrownBy(() -> service.cvFile(1L, 100L, 11L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("CV_NOT_FOUND");
        verifyNoInteractions(cvStorageService);
    }

    @Test
    void cvFileReturns404WhenFileIsGone() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findDetailForEmployer(11L, 100L))
                .thenReturn(Optional.of(detailRow(TrangThaiUngTuyen.VIEWED)));
        when(cvStorageService.doc(any())).thenThrow(new java.io.UncheckedIOException(
                new java.io.IOException("mất tệp")));

        assertThatThrownBy(() -> service.cvFile(1L, 100L, 11L))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("CV_NOT_FOUND");
    }

    @Test
    void updatesSubmittedToViewedWithTrimmedNote() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.SUBMITTED));
        when(hoSoUngTuyenRepository.updateStatus(eq(11L), eq(100L),
                eq(TrangThaiUngTuyen.SUBMITTED), eq(TrangThaiUngTuyen.VIEWED), eq("Đã xem CV"), any()))
                .thenReturn(Optional.of(statusRow(TrangThaiUngTuyen.VIEWED, "Đã xem CV")));

        CapNhatTrangThaiUngTuyenResponse response = service.updateStatus(
                1L, 100L, 11L, new CapNhatTrangThaiUngTuyenRequest(
                        TrangThaiUngTuyen.VIEWED, "  Đã xem CV  "));

        assertThat(response.applicationId()).isEqualTo(11L);
        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.VIEWED);
        assertThat(response.note()).isEqualTo("Đã xem CV");
        assertThat(response.updatedAt()).isNotNull();
        verify(thongBaoService).thongBaoDoiTrangThai(
                11L, TrangThaiUngTuyen.VIEWED, "Đã xem CV");
    }

    @Test
    void updatesViewedToInterview() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.VIEWED));
        when(hoSoUngTuyenRepository.updateStatus(eq(11L), eq(100L),
                eq(TrangThaiUngTuyen.VIEWED), eq(TrangThaiUngTuyen.INTERVIEW), any(), any()))
                .thenReturn(Optional.of(statusRow(TrangThaiUngTuyen.INTERVIEW, null)));

        CapNhatTrangThaiUngTuyenResponse response = service.updateStatus(
                1L, 100L, 11L, new CapNhatTrangThaiUngTuyenRequest(
                        TrangThaiUngTuyen.INTERVIEW, null));

        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.INTERVIEW);
    }

    @Test
    void updatesInterviewToHired() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.INTERVIEW));
        when(hoSoUngTuyenRepository.updateStatus(eq(11L), eq(100L),
                eq(TrangThaiUngTuyen.INTERVIEW), eq(TrangThaiUngTuyen.HIRED), any(), any()))
                .thenReturn(Optional.of(statusRow(TrangThaiUngTuyen.HIRED, null)));

        CapNhatTrangThaiUngTuyenResponse response = service.updateStatus(
                1L, 100L, 11L, new CapNhatTrangThaiUngTuyenRequest(
                        TrangThaiUngTuyen.HIRED, null));

        assertThat(response.status()).isEqualTo(TrangThaiUngTuyen.HIRED);
    }

    @Test
    void rejectsTransitionMissingFromMatrix() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.SUBMITTED));

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.INTERVIEW, null)))
                .isInstanceOf(AuthException.class)
                .satisfies(exception -> {
                    AuthException authException = (AuthException) exception;
                    assertThat(authException.getCode()).isEqualTo("UNG_TUYEN_INVALID_STATUS");
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getMessage())
                            .isEqualTo("Không thể chuyển sang trạng thái này.");
                });
        verify(hoSoUngTuyenRepository, never())
                .updateStatus(anyLong(), anyLong(), any(), any(), any(), any());
        verifyNoInteractions(thongBaoService);
    }

    @Test
    void rejectsCandidateOnlyTargetStatuses() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.SUBMITTED));

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.WITHDRAWN, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_INVALID_STATUS");

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.SUBMITTED, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_INVALID_STATUS");
    }

    @Test
    void rejectsChangeFromTerminalStatus() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.HIRED));

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.REJECTED, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_INVALID_STATUS");
    }

    @Test
    void returns404WhenApplicationIsUnknown() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.VIEWED, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_NOT_FOUND");
    }

    @Test
    void returns404WhenApplicationWasWithdrawn() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.WITHDRAWN));

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.VIEWED, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_NOT_FOUND");
        verify(hoSoUngTuyenRepository, never())
                .updateStatus(anyLong(), anyLong(), any(), any(), any(), any());
    }

    @Test
    void returns409WhenAnotherRequestChangedStatusFirst() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.SUBMITTED));
        when(hoSoUngTuyenRepository.updateStatus(anyLong(), anyLong(), any(), any(), any(), any()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.REJECTED, "Không phù hợp")))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("UNG_TUYEN_INVALID_STATUS");
    }

    @Test
    void keepsExistingNoteWhenNoteIsBlank() {
        givenEmployerAndOwnJob();
        when(hoSoUngTuyenRepository.findStatusForEmployer(11L, 100L))
                .thenReturn(Optional.of(TrangThaiUngTuyen.VIEWED));
        when(hoSoUngTuyenRepository.updateStatus(anyLong(), anyLong(), any(), any(), any(), any()))
                .thenReturn(Optional.of(statusRow(TrangThaiUngTuyen.REJECTED, "Ghi chú cũ")));

        CapNhatTrangThaiUngTuyenResponse response = service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.REJECTED, "   "));

        ArgumentCaptor<String> noteCaptor = ArgumentCaptor.forClass(String.class);
        verify(hoSoUngTuyenRepository).updateStatus(eq(11L), eq(100L),
                eq(TrangThaiUngTuyen.VIEWED), eq(TrangThaiUngTuyen.REJECTED), noteCaptor.capture(), any());
        assertThat(noteCaptor.getValue()).isNull();
        assertThat(response.note()).isEqualTo("Ghi chú cũ");
        verify(thongBaoService).thongBaoDoiTrangThai(
                11L, TrangThaiUngTuyen.REJECTED, "Ghi chú cũ");
    }

    @Test
    void rejectsJobOfAnotherEmployerOnStatusUpdate() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company()));
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(1L, 100L, 11L,
                new CapNhatTrangThaiUngTuyenRequest(TrangThaiUngTuyen.VIEWED, null)))
                .isInstanceOf(AuthException.class)
                .extracting(exception -> ((AuthException) exception).getCode())
                .isEqualTo("TIN_NOT_FOUND");
        verifyNoInteractions(hoSoUngTuyenRepository);
    }

    private static StatusUpdateRow statusRow(TrangThaiUngTuyen status, String note) {
        return new StatusUpdateRow(status, note, OffsetDateTime.parse("2026-12-07T09:00:00Z"));
    }

    private void givenProfileLists() {
        KyNangUngVien skill = new KyNangUngVien();
        skill.setSkillId(50L);
        skill.setSkillName("Java");
        skill.setLevel((short) 3);
        skill.setSource(NguonKyNang.MANUAL);
        when(kyNangUngVienRepository.findByHoSoProfileIdOrderBySkillNameAsc(7L))
                .thenReturn(List.of(skill));

        KinhNghiem experience = new KinhNghiem();
        experience.setExpId(60L);
        experience.setTitle("Backend Developer");
        experience.setCompany("Công ty Cũ");
        experience.setStartDate(java.time.LocalDate.parse("2023-01-01"));
        when(kinhNghiemRepository.findByHoSoProfileIdOrderByStartDateDescExpIdDesc(7L))
                .thenReturn(List.of(experience));

        HocVan education = new HocVan();
        education.setEduId(70L);
        education.setSchool("Đại học Bách Khoa");
        when(hocVanRepository.findByHoSoProfileIdOrderByStartDateDescEduIdDesc(7L))
                .thenReturn(List.of(education));
    }

    private static EmployerApplicationDetailRow detailRow(TrangThaiUngTuyen status) {
        return new EmployerApplicationDetailRow(
                11L, 100L, 7L, "Em rất mong muốn vị trí này.", null, status,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"), new BigDecimal("92.50"),
                List.of("Java", "Spring Boot"), List.of("Docker"),
                "Nguyễn Văn A", "0900000000", "Hà Nội", "Backend Developer",
                15_000_000L, 25_000_000L, "FULLTIME", "candidate@example.com",
                30L, "cv-nguyen-van-a.docx", "7/cv-file.docx", "DOCX", 128,
                OffsetDateTime.parse("2026-12-06T08:00:00Z"), null, "DONE");
    }

    private void givenEmployerAndOwnJob() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account(VaiTroTaiKhoan.EMPLOYER)));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(company()));
        when(tinTuyenDungRepository.findByJobIdAndCompanyId(100L, 5L))
                .thenReturn(Optional.of(new TinTuyenDung()));
    }

    private static EmployerApplicationRow row(Long applicationId,
                                              Long profileId,
                                              String fullName,
                                              String desiredPosition,
                                              BigDecimal matchScore) {
        return new EmployerApplicationRow(
                applicationId,
                profileId,
                fullName,
                desiredPosition,
                TrangThaiUngTuyen.SUBMITTED,
                OffsetDateTime.parse("2026-12-07T08:00:00Z"),
                matchScore);
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("employer@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }

    private static CongTy company() {
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        company.setAccountId(1L);
        company.setName("Công ty Test");
        return company;
    }
}
