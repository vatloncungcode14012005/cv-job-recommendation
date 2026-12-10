package vn.tuyendung.backend.candidate.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.http.HttpStatus;

import vn.tuyendung.backend.candidate.dto.PhanHoiRequest;
import vn.tuyendung.backend.candidate.dto.PhanHoiResponse;
import vn.tuyendung.backend.candidate.dto.SavedJobListItemResponse;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository.SavedJobRow;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

@ExtendWith(MockitoExtension.class)
class PhanHoiServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;
    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;
    @Mock
    private PhanHoiRepository phanHoiRepository;

    private PhanHoiService service;

    @BeforeEach
    void setUp() {
        service = new PhanHoiService(
                hoSoUngVienRepository, tinTuyenDungRepository, phanHoiRepository);
    }

    @Test
    void recordsEventForCandidate() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.existsById(100L)).thenReturn(true);
        when(phanHoiRepository.insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.SAVE),
                any(OffsetDateTime.class))).thenReturn(42L);

        PhanHoiResponse response = service.record(
                account(1L), new PhanHoiRequest(100L, HanhDongPhanHoi.SAVE));

        assertThat(response.feedbackId()).isEqualTo(42L);
        assertThat(response.jobId()).isEqualTo(100L);
        assertThat(response.action()).isEqualTo(HanhDongPhanHoi.SAVE);
        assertThat(response.recordedAt()).isNotNull();
    }

    @Test
    void recordsViewEventToo() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.existsById(100L)).thenReturn(true);
        when(phanHoiRepository.insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.VIEW),
                any(OffsetDateTime.class))).thenReturn(43L);

        PhanHoiResponse response = service.record(
                account(1L), new PhanHoiRequest(100L, HanhDongPhanHoi.VIEW));

        assertThat(response.action()).isEqualTo(HanhDongPhanHoi.VIEW);
        verify(phanHoiRepository).insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.VIEW),
                any(OffsetDateTime.class));
    }

    @Test
    void rejectsUnknownJob() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> service.record(
                account(1L), new PhanHoiRequest(999L, HanhDongPhanHoi.SAVE)))
                .isInstanceOfSatisfying(AuthException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("TIN_NOT_FOUND");
                    assertThat(exception.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                });

        verify(phanHoiRepository, never()).insertEvent(any(), any(), any(), any());
    }

    @Test
    void rejectsCandidateWithoutProfile() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.record(
                account(1L), new PhanHoiRequest(100L, HanhDongPhanHoi.SAVE)))
                .isInstanceOf(HoSoNotFoundException.class);

        verifyNoInteractions(tinTuyenDungRepository, phanHoiRepository);
    }

    @Test
    void listsSavedJobsNewestFirst() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(phanHoiRepository.findSavedJobs(2L)).thenReturn(List.of(
                new SavedJobRow(100L, "Backend Developer", "ACME", "logo.png", "Hà Nội",
                        "FULLTIME", new BigDecimal("1500"), new BigDecimal("2500"),
                        LocalDate.parse("2026-12-30"), 3L, "IT",
                        OffsetDateTime.parse("2026-12-08T10:00:00+07:00"), true)));

        List<SavedJobListItemResponse> items = service.listSaved(account(1L));

        assertThat(items).hasSize(1);
        SavedJobListItemResponse item = items.get(0);
        assertThat(item.jobId()).isEqualTo(100L);
        assertThat(item.title()).isEqualTo("Backend Developer");
        assertThat(item.companyName()).isEqualTo("ACME");
        assertThat(item.salaryMin()).isEqualByComparingTo("1500");
        assertThat(item.salaryMax()).isEqualByComparingTo("2500");
        assertThat(item.deadline()).isEqualTo(LocalDate.parse("2026-12-30"));
        assertThat(item.industryName()).isEqualTo("IT");
        assertThat(item.savedAt()).isEqualTo(OffsetDateTime.parse("2026-12-08T10:00:00+07:00"));
        assertThat(item.open()).isTrue();
    }

    @Test
    void listSavedRejectsCandidateWithoutProfile() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listSaved(account(1L)))
                .isInstanceOf(HoSoNotFoundException.class);

        verifyNoInteractions(tinTuyenDungRepository, phanHoiRepository);
    }

    @Test
    void saveJobAndUnsaveJobDelegateToFeedbackEvents() {
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(profile()));
        when(tinTuyenDungRepository.existsById(100L)).thenReturn(true);
        when(phanHoiRepository.insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.SAVE),
                any(OffsetDateTime.class))).thenReturn(11L);
        when(phanHoiRepository.insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.UNSAVE),
                any(OffsetDateTime.class))).thenReturn(12L);

        PhanHoiResponse saved = service.saveJob(account(1L), 100L);
        service.unsaveJob(account(1L), 100L);

        assertThat(saved.action()).isEqualTo(HanhDongPhanHoi.SAVE);
        verify(phanHoiRepository).insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.SAVE),
                any(OffsetDateTime.class));
        verify(phanHoiRepository).insertEvent(eq(2L), eq(100L), eq(HanhDongPhanHoi.UNSAVE),
                any(OffsetDateTime.class));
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
}
