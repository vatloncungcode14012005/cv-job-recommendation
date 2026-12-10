package vn.tuyendung.backend.candidate.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.tuyendung.backend.candidate.dto.HoSoResponse;
import vn.tuyendung.backend.candidate.dto.ProfileCreateRequest;
import vn.tuyendung.backend.candidate.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.common.entity.HinhThucLamViec;
import vn.tuyendung.backend.candidate.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.candidate.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.candidate.repository.CvRepository;
import vn.tuyendung.backend.recommendation.repository.EmbeddingRepository;
import vn.tuyendung.backend.candidate.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.candidate.repository.HocVanRepository;
import vn.tuyendung.backend.recommendation.repository.KetQuaGoiYRepository;
import vn.tuyendung.backend.candidate.repository.KinhNghiemRepository;
import vn.tuyendung.backend.candidate.repository.KyNangUngVienRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoSoUngVienServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    @Mock
    private CvRepository cvRepository;

    @Mock
    private KyNangUngVienRepository kyNangUngVienRepository;

    @Mock
    private KinhNghiemRepository kinhNghiemRepository;

    @Mock
    private HocVanRepository hocVanRepository;

    @Mock
    private EmbeddingRepository embeddingRepository;

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    private HoSoUngVienService service;

    @BeforeEach
    void setUp() {
        service = new HoSoUngVienService(
                hoSoUngVienRepository,
                ketQuaGoiYRepository,
                cvRepository,
                kyNangUngVienRepository,
                kinhNghiemRepository,
                hocVanRepository,
                embeddingRepository,
                taiKhoanRepository);
    }

    @Test
    void createHoSoReturnsSavedResponse() {
        TaiKhoan account = account(1L);
        ProfileCreateRequest request = new ProfileCreateRequest(
                "Nguyen Van A",
                "a@example.com",
                "0901234567",
                "Ha Noi",
                20_000_000L,
                30_000_000L,
                "Lap trinh vien",
                "FULLTIME"
        );
        HoSoUngVien saved = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenReturn(saved);

        HoSoResponse response = service.createHoSo(account, request);

        assertThat(response.fullName()).isEqualTo("Nguyen Van A");
        assertThat(response.phone()).isEqualTo("0901234567");
        assertThat(response.location()).isEqualTo("Ha Noi");
        assertThat(response.desiredPosition()).isEqualTo("Lap trinh vien");
        assertThat(response.desiredSalaryMin()).isEqualTo(20_000_000L);
        assertThat(response.desiredSalaryMax()).isEqualTo(30_000_000L);
        assertThat(response.workType()).isEqualTo("FULLTIME");
        assertThat(response.visibilityFlag()).isTrue();
        assertThat(response.profileStatus()).isEqualTo(TrangThaiHoSo.NO_CV);
        assertThat(response.updatedAt()).isNotNull();

        ArgumentCaptor<HoSoUngVien> captor = ArgumentCaptor.forClass(HoSoUngVien.class);
        verify(hoSoUngVienRepository).save(captor.capture());
        assertThat(captor.getValue().getProfileStatus()).isEqualTo(TrangThaiHoSo.NO_CV);
    }

    @Test
    void createHoSoThrowsWhenAlreadyExists() {
        TaiKhoan account = account(1L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(buildHoSo(1L, account)));

        assertThatThrownBy(() -> service.createHoSo(account, new ProfileCreateRequest(
                "Nguyen Van A", "a@example.com", null, null, null, null, null, null)))
                .isInstanceOf(HoSoDaTonTaiException.class);
    }

    @Test
    void updateHoSoReturnsUpdatedResponse() {
        TaiKhoan account = account(1L);
        HoSoUngVien existing = buildHoSo(1L, account);
        ProfileUpdateRequest request = new ProfileUpdateRequest(
                "Nguyen Van A Updated",
                "a@example.com",
                "0901111111",
                "Ha Noi",
                25_000_000L,
                35_000_000L,
                "Lap trinh vien",
                "FULLTIME",
                false
        );
        HoSoUngVien saved = buildHoSo(1L, account);
        saved.setFullName("Nguyen Van A Updated");
        saved.setPhone("0901111111");
        saved.setVisibilityFlag(false);
        saved.setDesiredSalaryMin(25_000_000L);
        saved.setDesiredSalaryMax(35_000_000L);
        saved.setUpdatedAt(OffsetDateTime.now());
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));
        when(hoSoUngVienRepository.save(any())).thenReturn(saved);

        HoSoResponse response = service.updateHoSo(account, request);

        assertThat(response.fullName()).isEqualTo("Nguyen Van A Updated");
        assertThat(response.visibilityFlag()).isFalse();
        assertThat(response.desiredSalaryMin()).isEqualTo(25_000_000L);
        assertThat(response.desiredSalaryMax()).isEqualTo(35_000_000L);
        assertThat(response.phone()).isEqualTo("0901111111");
    }

    @Test
    void updateHoSoThrowsWhenNotFound() {
        TaiKhoan account = account(1L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateHoSo(account, new ProfileUpdateRequest(
                "Nguyen Van A", "a@example.com", null, null, null, null, null, null, null)))
                .isInstanceOf(HoSoNotFoundException.class);
    }

    @Test
    void updateVisibilityTogglesFlagAndReturnsResponse() {
        TaiKhoan account = account(1L);
        HoSoUngVien existing = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HoSoResponse response = service.updateVisibility(account, false);

        assertThat(response.visibilityFlag()).isFalse();
        assertThat(existing.getVisibilityFlag()).isFalse();
        verify(hoSoUngVienRepository).save(existing);
    }

    @Test
    void updateHoSoMarksRecommendationsStale() {
        TaiKhoan account = account(1L);
        HoSoUngVien existing = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenReturn(existing);

        service.updateHoSo(account, updateRequest(20_000_000L, 30_000_000L));

        verify(ketQuaGoiYRepository).danhDauCanTinhLai(org.mockito.ArgumentMatchers.eq(1L),
                any(OffsetDateTime.class));
    }

    @Test
    void createHoSoDoesNotMarkRecommendationsStale() {
        TaiKhoan account = account(1L);
        HoSoUngVien saved = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenReturn(saved);

        service.createHoSo(account, new ProfileCreateRequest(
                "Nguyen Van A", "a@example.com", "0901234567", "Ha Noi",
                20_000_000L, 30_000_000L, "Lap trinh vien", "FULLTIME"));

        verify(ketQuaGoiYRepository, org.mockito.Mockito.never())
                .danhDauCanTinhLai(any(), any());
    }

    @Test
    void updateVisibilityDoesNotMarkRecommendationsStale() {
        TaiKhoan account = account(1L);
        HoSoUngVien existing = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenReturn(existing);

        service.updateVisibility(account, false);

        verify(ketQuaGoiYRepository, org.mockito.Mockito.never())
                .danhDauCanTinhLai(any(), any());
    }

    @Test
    void updateVisibilityThrowsWhenNotFound() {
        TaiKhoan account = account(1L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateVisibility(account, true))
                .isInstanceOf(HoSoNotFoundException.class);
    }

    @Test
    void getHoSoReturnsExistingResponse() {
        TaiKhoan account = account(1L);
        HoSoUngVien existing = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));

        HoSoResponse response = service.getHoSo(account);

        assertThat(response.profileId()).isEqualTo(1L);
        assertThat(response.fullName()).isEqualTo(existing.getFullName());
        assertThat(response.email()).isEqualTo(account.getEmail());
    }

    @Test
    void getHoSoThrowsWhenNotFound() {
        TaiKhoan account = account(1L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getHoSo(account))
                .isInstanceOf(HoSoNotFoundException.class);
    }

    @Test
    void withdrawConsentAndDeleteDataSoftDeletesAndClearsPersonalData() {
        TaiKhoan account = account(1L);
        account.setConsentAt(OffsetDateTime.now().minusDays(5));
        HoSoUngVien existing = buildHoSo(1L, account);
        existing.setProfileStatus(TrangThaiHoSo.CONFIRMED);
        existing.setVisibilityFlag(true);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.of(existing));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));

        service.withdrawConsentAndDeleteData(account);

        assertThat(existing.getDeletedAt()).isNotNull();
        assertThat(existing.getVisibilityFlag()).isFalse();
        assertThat(existing.getProfileStatus()).isEqualTo(TrangThaiHoSo.NO_CV);
        verify(hoSoUngVienRepository).save(existing);
        verify(cvRepository).softDeleteAllByProfile(eq(1L), any(OffsetDateTime.class));
        verify(kyNangUngVienRepository).deleteByProfile(1L);
        verify(kinhNghiemRepository).deleteByProfile(1L);
        verify(hocVanRepository).deleteByProfile(1L);
        verify(embeddingRepository).deleteByProfileId(1L);
        verify(ketQuaGoiYRepository).danhDauCanTinhLai(eq(1L), any(OffsetDateTime.class));
        assertThat(account.getConsentAt()).isNull();
        verify(taiKhoanRepository).save(account);
    }

    private ProfileUpdateRequest updateRequest(Long luongMin, Long luongMax) {
        return new ProfileUpdateRequest(
                "Nguyen Van B",
                "a@example.com",
                "0901234567",
                "Ha Noi",
                luongMin,
                luongMax,
                "Lap trinh vien",
                "FULLTIME",
                true
        );
    }

    private HoSoUngVien buildHoSo(Long id, TaiKhoan account) {
        HoSoUngVien hoSo = new HoSoUngVien();
        hoSo.setProfileId(id);
        hoSo.setTaiKhoan(account);
        hoSo.setFullName("Nguyen Van A");
        hoSo.setPhone("0901234567");
        hoSo.setLocation("Ha Noi");
        hoSo.setDesiredPosition("Lap trinh vien");
        hoSo.setDesiredSalaryMin(20_000_000L);
        hoSo.setDesiredSalaryMax(30_000_000L);
        hoSo.setWorkType(HinhThucLamViec.FULLTIME);
        hoSo.setVisibilityFlag(true);
        hoSo.setProfileStatus(TrangThaiHoSo.NO_CV);
        hoSo.setUpdatedAt(OffsetDateTime.now());
        return hoSo;
    }

    private TaiKhoan account(Long id) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(id);
        account.setEmail("a@example.com");
        account.setRole(VaiTroTaiKhoan.CANDIDATE);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
