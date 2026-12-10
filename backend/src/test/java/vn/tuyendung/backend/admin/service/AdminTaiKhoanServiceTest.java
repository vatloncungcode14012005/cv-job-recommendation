package vn.tuyendung.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import vn.tuyendung.backend.admin.dto.AdminTaiKhoanListItemResponse;
import vn.tuyendung.backend.admin.dto.AdminTaiKhoanStatusRequest;
import vn.tuyendung.backend.auth.entity.TaiKhoan;
import vn.tuyendung.backend.auth.entity.TrangThaiTaiKhoan;
import vn.tuyendung.backend.auth.entity.VaiTroTaiKhoan;
import vn.tuyendung.backend.auth.exception.AuthException;
import vn.tuyendung.backend.auth.repository.TaiKhoanRepository;

@ExtendWith(MockitoExtension.class)
class AdminTaiKhoanServiceTest {

    @Mock
    private TaiKhoanRepository taiKhoanRepository;

    private AdminTaiKhoanService service;

    @BeforeEach
    void setUp() {
        service = new AdminTaiKhoanService(taiKhoanRepository);
    }

    // ----------- danh sách -----------

    @Test
    void listReturnsPageFilteredByRole() {
        TaiKhoan account = account(VaiTroTaiKhoan.ADMIN, TrangThaiTaiKhoan.ACTIVE);
        Page<TaiKhoan> page = new PageImpl<>(List.of(account), PageRequest.of(0, 20), 1);
        when(taiKhoanRepository.search(eq("ADMIN"), any(), any(Pageable.class)))
                .thenReturn(page);

        Page<AdminTaiKhoanListItemResponse> result = service.list(
                VaiTroTaiKhoan.ADMIN, null, PageRequest.of(0, 20));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).accountId()).isEqualTo(1L);
        assertThat(result.getContent().get(0).email()).isEqualTo("admin@example.com");
        assertThat(result.getContent().get(0).role()).isEqualTo(VaiTroTaiKhoan.ADMIN);
        assertThat(result.getContent().get(0).status()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
    }

    @Test
    void listReturnsPageFilteredByStatus() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED);
        Page<TaiKhoan> page = new PageImpl<>(List.of(account), PageRequest.of(0, 20), 1);
        when(taiKhoanRepository.search(any(), eq("LOCKED"), any(Pageable.class)))
                .thenReturn(page);

        Page<AdminTaiKhoanListItemResponse> result = service.list(
                null, TrangThaiTaiKhoan.LOCKED, PageRequest.of(0, 20));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).status()).isEqualTo(TrangThaiTaiKhoan.LOCKED);
    }

    @Test
    void listReturnsPageFilteredByRoleAndStatus() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER, TrangThaiTaiKhoan.ACTIVE);
        Page<TaiKhoan> page = new PageImpl<>(List.of(account), PageRequest.of(0, 20), 1);
        when(taiKhoanRepository.search(eq("EMPLOYER"),
                eq("ACTIVE"), any(Pageable.class)))
                .thenReturn(page);

        Page<AdminTaiKhoanListItemResponse> result = service.list(
                VaiTroTaiKhoan.EMPLOYER, TrangThaiTaiKhoan.ACTIVE, PageRequest.of(0, 20));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).role()).isEqualTo(VaiTroTaiKhoan.EMPLOYER);
        assertThat(result.getContent().get(0).status()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
    }

    @Test
    void listReturnsAllWhenFiltersNull() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE);
        Page<TaiKhoan> page = new PageImpl<>(List.of(account), PageRequest.of(0, 20), 1);
        when(taiKhoanRepository.search(any(), any(), any(Pageable.class)))
                .thenReturn(page);

        Page<AdminTaiKhoanListItemResponse> result = service.list(
                null, null, PageRequest.of(0, 20));

        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    // ----------- chi tiết -----------

    @Test
    void getDetailReturnsDetailWhenFound() {
        TaiKhoan account = account(VaiTroTaiKhoan.ADMIN, TrangThaiTaiKhoan.ACTIVE);
        account.setLastLoginAt(OffsetDateTime.parse("2026-12-07T08:00:00Z"));
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));

        var detail = service.getDetail(1L);

        assertThat(detail.accountId()).isEqualTo(1L);
        assertThat(detail.email()).isEqualTo("admin@example.com");
        assertThat(detail.role()).isEqualTo(VaiTroTaiKhoan.ADMIN);
        assertThat(detail.status()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
        assertThat(detail.lastLoginAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-07T08:00:00Z"));
    }

    @Test
    void getDetailThrows404WhenNotFound() {
        when(taiKhoanRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDetail(999L))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(authException.getCode())
                            .isEqualTo("AUTH_ACCOUNT_NOT_FOUND");
                });
    }

    // ----------- đổi trạng thái -----------

    @Test
    void capNhatTrangThaiActiveToLockedSuccess() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE);
        account.setAccountId(2L);
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account));
        when(taiKhoanRepository.save(any(TaiKhoan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.capNhatTrangThai(2L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.LOCKED));

        assertThat(account.getStatus()).isEqualTo(TrangThaiTaiKhoan.LOCKED);
        verify(taiKhoanRepository).save(account);
    }

    @Test
    void capNhatTrangThaiLockedToActiveSuccess() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.LOCKED);
        account.setAccountId(2L);
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account));
        when(taiKhoanRepository.save(any(TaiKhoan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.capNhatTrangThai(2L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.ACTIVE));

        assertThat(account.getStatus()).isEqualTo(TrangThaiTaiKhoan.ACTIVE);
        verify(taiKhoanRepository).save(account);
    }

    @Test
    void capNhatTrangThaiIdempotentSameStatusNoSave() {
        TaiKhoan account = account(VaiTroTaiKhoan.EMPLOYER, TrangThaiTaiKhoan.ACTIVE);
        account.setAccountId(2L);
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account));

        service.capNhatTrangThai(2L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.ACTIVE));

        verify(taiKhoanRepository, never()).save(any());
    }

    @Test
    void capNhatTrangThaiThrows403WhenLockingOwnAccount() {
        TaiKhoan account = account(VaiTroTaiKhoan.ADMIN, TrangThaiTaiKhoan.ACTIVE);
        when(taiKhoanRepository.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.capNhatTrangThai(1L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.LOCKED)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus())
                            .isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(authException.getCode())
                            .isEqualTo("AUTH_CANNOT_LOCK_OWN_ACCOUNT");
                });
    }

    @Test
    void capNhatTrangThaiThrows409WhenCurrentStatusInvalid() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE,
                TrangThaiTaiKhoan.UNVERIFIED);
        account.setAccountId(2L);
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.capNhatTrangThai(2L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.LOCKED)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus())
                            .isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode())
                            .isEqualTo("AUTH_INVALID_STATUS_TRANSITION");
                });
    }

    @Test
    void capNhatTrangThaiThrows409WhenNewStatusInvalid() {
        TaiKhoan account = account(VaiTroTaiKhoan.CANDIDATE, TrangThaiTaiKhoan.ACTIVE);
        account.setAccountId(2L);
        when(taiKhoanRepository.findById(2L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.capNhatTrangThai(2L, 1L,
                new AdminTaiKhoanStatusRequest(TrangThaiTaiKhoan.UNVERIFIED)))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authException = (AuthException) ex;
                    assertThat(authException.getStatus())
                            .isEqualTo(HttpStatus.CONFLICT);
                    assertThat(authException.getCode())
                            .isEqualTo("AUTH_INVALID_STATUS_TRANSITION");
                });
    }

    // ----- trợ giúp -----

    private static TaiKhoan account(VaiTroTaiKhoan role,
                                    TrangThaiTaiKhoan status) {
        TaiKhoan account = new TaiKhoan();
        account.setAccountId(1L);
        account.setEmail("admin@example.com");
        account.setRole(role);
        account.setStatus(status);
        return account;
    }
}
