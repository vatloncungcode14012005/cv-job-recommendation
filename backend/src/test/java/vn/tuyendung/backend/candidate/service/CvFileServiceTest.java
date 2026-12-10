package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.candidate.entity.Cv;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.candidate.entity.LoaiTepCv;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngTuyenRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvFileServiceTest {

    @Mock
    private CvRepository cvRepository;
    @Mock
    private CongTyRepository congTyRepository;
    @Mock
    private HoSoUngTuyenRepository hoSoUngTuyenRepository;
    @Mock
    private CvStorageService cvStorageService;

    private CvFileService service;

    @BeforeEach
    void setUp() {
        service = new CvFileService(cvRepository, congTyRepository, hoSoUngTuyenRepository, cvStorageService);
    }

    @Test
    void candidateOwnerCanLoadOwnActiveCv() {
        Cv cv = sampleCv(10L, 1L, true, TrangThaiHoSo.CONFIRMED);
        when(cvRepository.findByIdWithProfile(10L)).thenReturn(Optional.of(cv));
        when(cvStorageService.doc("2/cv.pdf")).thenReturn(new byte[] {1, 2, 3});

        CvFileService.CvFileData data = service.loadFile(1L, VaiTroTaiKhoan.CANDIDATE, 10L);

        assertThat(data.data()).containsExactly(1, 2, 3);
        assertThat(data.fileName()).isEqualTo("cv.pdf");
        assertThat(data.contentType()).isEqualTo("application/pdf");
    }

    @Test
    void employerCanLoadAppliedCvEvenWhenProfileHidden() {
        Cv cv = sampleCv(10L, 1L, false, TrangThaiHoSo.CONFIRMED);
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        when(cvRepository.findByIdWithProfile(10L)).thenReturn(Optional.of(cv));
        when(congTyRepository.findByAccountId(2L)).thenReturn(Optional.of(company));
        when(hoSoUngTuyenRepository.existsForEmployerAndCv(5L, 10L)).thenReturn(true);
        when(cvStorageService.doc("2/cv.pdf")).thenReturn(new byte[] {4, 5});

        CvFileService.CvFileData data = service.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L);

        assertThat(data.data()).containsExactly(4, 5);
    }

    @Test
    void employerCanLoadVisibleConfirmedProfileCv() {
        Cv cv = sampleCv(10L, 1L, true, TrangThaiHoSo.CONFIRMED);
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        when(cvRepository.findByIdWithProfile(10L)).thenReturn(Optional.of(cv));
        when(congTyRepository.findByAccountId(2L)).thenReturn(Optional.of(company));
        when(hoSoUngTuyenRepository.existsForEmployerAndCv(5L, 10L)).thenReturn(false);
        when(cvStorageService.doc("2/cv.pdf")).thenReturn(new byte[] {9});

        CvFileService.CvFileData data = service.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L);

        assertThat(data.data()).containsExactly(9);
    }

    @Test
    void employerRejectedWhenProfileHiddenAndNotApplied() {
        Cv cv = sampleCv(10L, 1L, false, TrangThaiHoSo.CONFIRMED);
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        when(cvRepository.findByIdWithProfile(10L)).thenReturn(Optional.of(cv));
        when(congTyRepository.findByAccountId(2L)).thenReturn(Optional.of(company));
        when(hoSoUngTuyenRepository.existsForEmployerAndCv(5L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> service.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authEx = (AuthException) ex;
                    assertThat(authEx.getCode()).isEqualTo("PROFILE_HIDDEN");
                    assertThat(authEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                });
    }

    @Test
    void purgedCvThrowsCvFilePurgedWithMsg13() {
        Cv cv = sampleCv(10L, 1L, true, TrangThaiHoSo.CONFIRMED);
        cv.setFilePurgedAt(OffsetDateTime.now().minusDays(1));
        CongTy company = new CongTy();
        company.setCompanyId(5L);
        when(cvRepository.findByIdWithProfile(10L)).thenReturn(Optional.of(cv));
        when(congTyRepository.findByAccountId(2L)).thenReturn(Optional.of(company));
        when(hoSoUngTuyenRepository.existsForEmployerAndCv(5L, 10L)).thenReturn(true);

        assertThatThrownBy(() -> service.loadFile(2L, VaiTroTaiKhoan.EMPLOYER, 10L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authEx = (AuthException) ex;
                    assertThat(authEx.getCode()).isEqualTo("CV_FILE_PURGED");
                    assertThat(authEx.getMessage()).contains("Ứng viên đã xóa tệp CV này");
                });
    }

    private Cv sampleCv(Long cvId, Long ownerAccountId, boolean visible, TrangThaiHoSo status) {
        TaiKhoan owner = new TaiKhoan();
        owner.setAccountId(ownerAccountId);
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(2L);
        hoSo.setTaiKhoan(owner);
        hoSo.setVisibilityFlag(visible);
        hoSo.setProfileStatus(status);
        Cv cv = new Cv();
        cv.setCvId(cvId);
        cv.setHoSo(hoSo);
        cv.setFileName("cv.pdf");
        cv.setFilePath("2/cv.pdf");
        cv.setFileType(LoaiTepCv.PDF);
        return cv;
    }
}

