package vn.tuyendung.backend.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.tuyendung.backend.auth.dto.HoSoResponse;
import vn.tuyendung.backend.auth.dto.ProfileCreateRequest;
import vn.tuyendung.backend.auth.dto.ProfileUpdateRequest;
import vn.tuyendung.backend.auth.entity.HinhThucLamViec;
import vn.tuyendung.backend.auth.entity.HoSoUngVien;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiHoSo;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.repository.HoSoUngVienRepository;
import vn.tuyendung.backend.auth.repository.KetQuaGoiYRepository;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoSoUngVienServiceTest {

    @Mock
    private HoSoUngVienRepository hoSoUngVienRepository;

    @Mock
    private KetQuaGoiYRepository ketQuaGoiYRepository;

    private HoSoUngVienService service;

    @BeforeEach
    void setUp() {
        service = new HoSoUngVienService(hoSoUngVienRepository, ketQuaGoiYRepository);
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
                "Ha Noi",
                "FULLTIME",
                "Full-stack web",
                "zalo: 0901234567"
        );
        HoSoUngVien saved = buildHoSo(1L, account);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());
        when(hoSoUngVienRepository.save(any(HoSoUngVien.class))).thenReturn(saved);

        HoSoResponse response = service.createHoSo(account, request);

        assertThat(response.fullName()).isEqualTo("Nguyen Van A");
        assertThat(response.phone()).isEqualTo("0901234567");
        assertThat(response.location()).isEqualTo("Ha Noi");
        assertThat(response.desiredPosition()).isEqualTo("Lap trinh vien");
        assertThat(response.luongMin()).isEqualTo(20_000_000L);
        assertThat(response.luongMax()).isEqualTo(30_000_000L);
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
                "Nguyen Van A", "a@example.com", null, null, null, null, null, null, null, null, null)))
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
                "Ha Noi",
                "FULLTIME",
                "Full-stack web",
                "zalo: 0901111111",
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
        assertThat(response.luongMin()).isEqualTo(25_000_000L);
        assertThat(response.luongMax()).isEqualTo(35_000_000L);
        assertThat(response.phone()).isEqualTo("0901111111");
    }

    @Test
    void updateHoSoThrowsWhenNotFound() {
        TaiKhoan account = account(1L);
        when(hoSoUngVienRepository.findByTaiKhoanAccountId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateHoSo(account, new ProfileUpdateRequest(
                "Nguyen Van A", "a@example.com", null, null, null, null, null, null, null, null, null, null)))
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
                20_000_000L, 30_000_000L, "Lap trinh vien", "Ha Noi",
                "FULLTIME", "Full-stack web", "zalo: 0901234567"));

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

    private ProfileUpdateRequest updateRequest(Long luongMin, Long luongMax) {
        return new ProfileUpdateRequest(
                "Nguyen Van B",
                "a@example.com",
                "0901234567",
                "Ha Noi",
                luongMin,
                luongMax,
                "Lap trinh vien",
                "Ha Noi",
                "FULLTIME",
                "Full-stack web",
                "zalo: 0901234567",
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
