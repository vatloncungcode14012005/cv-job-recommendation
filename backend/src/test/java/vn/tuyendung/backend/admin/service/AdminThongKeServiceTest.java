package vn.tuyendung.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import vn.tuyendung.backend.admin.dto.AdminThongKeResponse;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.candidate.entity.HanhDongPhanHoi;
import vn.tuyendung.backend.candidate.entity.NguonKyNang;
import vn.tuyendung.backend.job.entity.TrangThaiTin;
import vn.tuyendung.backend.candidate.entity.TrangThaiUngTuyen;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.candidate.repository.PhanHoiRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;
import vn.tuyendung.backend.job.repository.TinTuyenDungRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;

@ExtendWith(MockitoExtension.class)
class AdminThongKeServiceTest {

    @Mock
    private TinTuyenDungRepository tinTuyenDungRepository;
    @Mock
    private TaiKhoanRepository taiKhoanRepository;
    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;
    @Mock
    private CvRepository cvRepository;
    @Mock
    private PhanHoiRepository phanHoiRepository;
    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;
    @Mock
    private EmbeddingRepository embeddingRepository;

    private AdminThongKeService service;

    @BeforeEach
    void setUp() {
        service = new AdminThongKeService(
                tinTuyenDungRepository,
                taiKhoanRepository,
                hoSoUngTuyenRepository,
                cvRepository,
                phanHoiRepository,
                kyNangUngVienRepository,
                embeddingRepository
        );
    }

    @Test
    void thongKeReturnsAggregatedCounts() {
        when(tinTuyenDungRepository.count()).thenReturn(200L);
        when(tinTuyenDungRepository.countByStatus(TrangThaiTin.DRAFT)).thenReturn(50L);
        when(tinTuyenDungRepository.countByStatus(TrangThaiTin.PENDING)).thenReturn(30L);
        when(tinTuyenDungRepository.countByStatus(TrangThaiTin.APPROVED)).thenReturn(100L);
        when(tinTuyenDungRepository.countByStatus(TrangThaiTin.REJECTED)).thenReturn(10L);
        when(tinTuyenDungRepository.countByStatus(TrangThaiTin.CLOSED)).thenReturn(10L);

        when(taiKhoanRepository.countByRole(VaiTroTaiKhoan.CANDIDATE)).thenReturn(400L);
        when(taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE)).thenReturn(350L);
        when(taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.UNVERIFIED)).thenReturn(40L);
        when(taiKhoanRepository.countByRoleAndStatus(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED)).thenReturn(10L);

        Map<TrangThaiUngTuyen, Long> demHoSo = new LinkedHashMap<>();
        demHoSo.put(TrangThaiUngTuyen.SUBMITTED, 50L);
        demHoSo.put(TrangThaiUngTuyen.VIEWED, 30L);
        demHoSo.put(TrangThaiUngTuyen.INTERVIEW, 10L);
        demHoSo.put(TrangThaiUngTuyen.HIRED, 5L);
        demHoSo.put(TrangThaiUngTuyen.REJECTED, 3L);
        demHoSo.put(TrangThaiUngTuyen.WITHDRAWN, 2L);
        when(hoSoUngTuyenRepository.demHoSoTheoTrangThai()).thenReturn(demHoSo);

        when(cvRepository.countActive()).thenReturn(80L);

        Map<HanhDongPhanHoi, Long> feedbackCounts = new LinkedHashMap<>();
        feedbackCounts.put(HanhDongPhanHoi.VIEW, 120L);
        feedbackCounts.put(HanhDongPhanHoi.SAVE, 35L);
        feedbackCounts.put(HanhDongPhanHoi.APPLY, 20L);
        feedbackCounts.put(HanhDongPhanHoi.SKIP, 15L);
        when(phanHoiRepository.countAllByAction()).thenReturn(feedbackCounts);
        when(kyNangUngVienRepository.countBySource(NguonKyNang.EXTRACTED)).thenReturn(150L);
        when(kyNangUngVienRepository.countBySource(NguonKyNang.MANUAL)).thenReturn(50L);
        when(embeddingRepository.countStats()).thenReturn(
                new EmbeddingRepository.EmbeddingStats(42L, 88L, "paraphrase-multilingual-MiniLM-L12-v2"));

        AdminThongKeResponse result = service.thongKe();

        assertThat(result.totalJobs()).isEqualTo(200L);
        assertThat(result.draftJobs()).isEqualTo(50L);
        assertThat(result.pendingJobs()).isEqualTo(30L);
        assertThat(result.approvedJobs()).isEqualTo(100L);
        assertThat(result.rejectedJobs()).isEqualTo(10L);
        assertThat(result.closedJobs()).isEqualTo(10L);

        assertThat(result.totalCandidates()).isEqualTo(400L);
        assertThat(result.activeCandidates()).isEqualTo(350L);
        assertThat(result.unverifiedCandidates()).isEqualTo(40L);
        assertThat(result.lockedCandidates()).isEqualTo(10L);

        assertThat(result.totalApplications()).isEqualTo(100L);
        assertThat(result.submittedApplications()).isEqualTo(50L);
        assertThat(result.viewedApplications()).isEqualTo(30L);
        assertThat(result.interviewApplications()).isEqualTo(10L);
        assertThat(result.hiredApplications()).isEqualTo(5L);
        assertThat(result.rejectedApplications()).isEqualTo(3L);
        assertThat(result.withdrawnApplications()).isEqualTo(2L);

        assertThat(result.totalCvs()).isEqualTo(80L);

        assertThat(result.aiTelemetry()).isNotNull();
        assertThat(result.aiTelemetry().totalFeedbackEvents()).isEqualTo(190L);
        assertThat(result.aiTelemetry().viewFeedbackCount()).isEqualTo(120L);
        assertThat(result.aiTelemetry().saveFeedbackCount()).isEqualTo(35L);
        assertThat(result.aiTelemetry().applyFeedbackCount()).isEqualTo(20L);
        assertThat(result.aiTelemetry().skipFeedbackCount()).isEqualTo(15L);
        assertThat(result.aiTelemetry().extractedSkillsCount()).isEqualTo(150L);
        assertThat(result.aiTelemetry().manualSkillsCount()).isEqualTo(50L);
        assertThat(result.aiTelemetry().extractedSkillRatio()).isEqualTo(75.0);
        assertThat(result.aiTelemetry().profileVectorsCount()).isEqualTo(42L);
        assertThat(result.aiTelemetry().jobVectorsCount()).isEqualTo(88L);
        assertThat(result.aiTelemetry().modelVersion()).isEqualTo("paraphrase-multilingual-MiniLM-L12-v2");
    }

    @Test
    void thongKeReturnsZeroWhenNoData() {
        when(tinTuyenDungRepository.count()).thenReturn(0L);
        when(tinTuyenDungRepository.countByStatus(any())).thenReturn(0L);
        when(taiKhoanRepository.countByRoleAndStatus(any(), any())).thenReturn(0L);
        when(taiKhoanRepository.countByRole(any())).thenReturn(0L);
        when(hoSoUngTuyenRepository.demHoSoTheoTrangThai()).thenReturn(Map.of());
        when(cvRepository.countActive()).thenReturn(0L);
        when(phanHoiRepository.countAllByAction()).thenReturn(Map.of());
        when(kyNangUngVienRepository.countBySource(any())).thenReturn(0L);
        when(embeddingRepository.countStats()).thenReturn(EmbeddingRepository.EmbeddingStats.empty());

        AdminThongKeResponse result = service.thongKe();

        assertThat(result.totalJobs()).isZero();
        assertThat(result.totalCandidates()).isZero();
        assertThat(result.totalApplications()).isZero();
        assertThat(result.totalCvs()).isZero();
        assertThat(result.aiTelemetry().totalFeedbackEvents()).isZero();
        assertThat(result.aiTelemetry().extractedSkillRatio()).isZero();
        assertThat(result.aiTelemetry().modelVersion()).isEqualTo("paraphrase-multilingual-MiniLM-L12-v2");
    }
}
