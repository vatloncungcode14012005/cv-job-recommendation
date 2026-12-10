package vn.tuyendung.backend.employer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;

import vn.tuyendung.backend.employer.dto.HoSoCongTyDTO;
import vn.tuyendung.backend.employer.dto.HoSoCongTyResult;
import vn.tuyendung.backend.employer.entity.CongTy;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.employer.exception.IndustryNotValidException;
import vn.tuyendung.backend.employer.repository.CongTyRepository;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

@ExtendWith(MockitoExtension.class)
class CongTyServiceTest {

    @Mock
    private CongTyRepository congTyRepository;

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    private CongTyService service;

    @BeforeEach
    void setUp() {
        service = new CongTyService(congTyRepository, taiKhoanRepository, jdbcTemplate);
    }

    @Test
    void getHoSoReturnsDtoWhenExists() {
        CongTy entity = existing(5L, 1L);
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(entity));

        Optional<HoSoCongTyDTO> result = service.getHoSo(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getCompanyId()).isEqualTo(5L);
        assertThat(result.get().getAccountId()).isEqualTo(1L);
        assertThat(result.get().getName()).isEqualTo("Công ty Cũ");
    }

    @Test
    void getHoSoReturnsEmptyWhenNotExists() {
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());

        assertThat(service.getHoSo(1L)).isEmpty();
    }

    @Test
    void createNewProfileReturnsCreated() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER);
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(1L))).thenReturn(1);
        when(congTyRepository.save(any(CongTy.class))).thenAnswer(invocation -> {
            CongTy saved = invocation.getArgument(0);
            saved.setCompanyId(10L);
            return saved;
        });

        HoSoCongTyResult result = service.capNhatHoSo(1L, request("  Công ty Mới  ", 1L));

        assertThat(result.created()).isTrue();
        assertThat(result.hoSo().getCompanyId()).isEqualTo(10L);
        assertThat(result.hoSo().getAccountId()).isEqualTo(1L);
        assertThat(result.hoSo().getName()).isEqualTo("Công ty Mới");
        assertThat(result.hoSo().getCreatedAt()).isNotNull();
        assertThat(result.hoSo().getUpdatedAt()).isNotNull();
    }

    @Test
    void updateExistingProfileReturnsNotCreatedAndKeepsCreatedAt() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER);
        CongTy entity = existing(5L, 1L);
        Instant createdAt = entity.getCreatedAt();
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.of(entity));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(2L))).thenReturn(1);
        when(congTyRepository.save(any(CongTy.class))).thenAnswer(invocation -> invocation.getArgument(0));

        HoSoCongTyResult result = service.capNhatHoSo(1L, request("Công ty Đã Cập Nhật", 2L));

        assertThat(result.created()).isFalse();
        assertThat(result.hoSo().getCompanyId()).isEqualTo(5L);
        assertThat(result.hoSo().getCreatedAt()).isEqualTo(createdAt);
        assertThat(result.hoSo().getName()).isEqualTo("Công ty Đã Cập Nhật");
        assertThat(result.hoSo().getIndustryId()).isEqualTo(2L);
    }

    @Test
    void skipsIndustryValidationWhenIndustryIdIsNull() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER);
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));
        when(congTyRepository.findByAccountId(1L)).thenReturn(Optional.empty());
        when(congTyRepository.save(any(CongTy.class))).thenAnswer(invocation -> {
            CongTy saved = invocation.getArgument(0);
            saved.setCompanyId(10L);
            return saved;
        });

        service.capNhatHoSo(1L, request("Công ty Mới", null));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void rejectsUnknownIndustry() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER);
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), eq(999L))).thenReturn(0);

        assertThatThrownBy(() -> service.capNhatHoSo(1L, request("Công ty Test", 999L)))
                .isInstanceOf(IndustryNotValidException.class);
    }

    @Test
    void rejectsNonEmployerAccount() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE);
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.capNhatHoSo(1L, request("Công ty Test", null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rejectsMissingAccount() {
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.capNhatHoSo(1L, request("Công ty Test", null)))
                .isInstanceOf(AuthException.class);
    }

    private static HoSoCongTyDTO request(String name, Long industryId) {
        HoSoCongTyDTO dto = new HoSoCongTyDTO();
        dto.setName(name);
        dto.setWebsite("https://example.com");
        dto.setAddress("Hà Nội");
        dto.setDescription("Mô tả công ty");
        dto.setLogoUrl("https://example.com/logo.png");
        dto.setIndustryId(industryId);
        dto.setCompanySize("10-50");
        return dto;
    }

    private static CongTy existing(Long companyId, Long accountId) {
        CongTy entity = new CongTy();
        entity.setCompanyId(companyId);
        entity.setAccountId(accountId);
        entity.setName("Công ty Cũ");
        entity.setWebsite("https://cu.com");
        entity.setAddress("Đà Nẵng");
        entity.setDescription("Mô tả cũ");
        entity.setLogoUrl("https://cu.com/logo.png");
        entity.setIndustryId(1L);
        entity.setCompanySize("10-50");
        entity.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        entity.setUpdatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        return entity;
    }

    private static TaiKhoan account(VaiTroTaiKhoan role) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("user@example.com");
        account.setRole(role);
        account.setStatus(TrangThaiTaiKhoan.ACTIVE);
        return account;
    }
}
