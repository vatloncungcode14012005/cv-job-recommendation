package vn.tuyendung.backend.job.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;

@ExtendWith(MockitoExtension.class)
class AutoCloseJobServiceTest {

    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    private AutoCloseJobService service;

    private final LocalDate today = LocalDate.of(2026, 12, 8);
    private final OffsetDateTime now = OffsetDateTime.parse("2026-12-08T10:00:00+07:00");

    @BeforeEach
    void setUp() {
        service = new AutoCloseJobService(tinTuyenDungRepository, ketQuaGoiYRepository);
    }

    @Test
    void closesExpiredJobsAndExpiresTheirCache() {
        when(tinTuyenDungRepository.findHetHanJobIds(TrangThaiTin.APPROVED, today))
                .thenReturn(List.of(5L, 9L));
        when(tinTuyenDungRepository.dongTinHetHan(
                TrangThaiTin.APPROVED, TrangThaiTin.CLOSED, today, now)).thenReturn(2);

        int soTin = service.xuLyHetHan(today, now);

        assertThat(soTin).isEqualTo(2);
        verify(tinTuyenDungRepository).dongTinHetHan(
                TrangThaiTin.APPROVED, TrangThaiTin.CLOSED, today, now);
        verify(ketQuaGoiYRepository).danhDauCanTinhLaiTheoJobs(List.of(5L, 9L), now);
    }

    @Test
    void doesNothingWhenNoJobIsExpired() {
        when(tinTuyenDungRepository.findHetHanJobIds(TrangThaiTin.APPROVED, today))
                .thenReturn(List.of());

        int soTin = service.xuLyHetHan(today, now);

        assertThat(soTin).isZero();
        verify(tinTuyenDungRepository, never()).dongTinHetHan(any(), any(), any(), any());
        verifyNoInteractions(ketQuaGoiYRepository);
    }
}
